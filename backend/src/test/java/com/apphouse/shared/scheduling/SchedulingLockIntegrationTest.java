package com.apphouse.shared.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.audit.infrastructure.scheduler.LogRetentionScheduler;
import com.apphouse.support.PostgresTestSupport;
import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.DefaultLockingTaskExecutor;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.LockingTaskExecutor;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=scheduling-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class SchedulingLockIntegrationTest extends PostgresTestSupport {

    private static final String LOCK_NAME = "hist018-mutual-exclusion";

    @Autowired
    private DataSource dataSource;

    @Autowired
    private Environment environment;

    @Autowired
    private LockProvider lockProvider;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update("DELETE FROM shedlock WHERE name = ?", LOCK_NAME);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM shedlock WHERE name = ?", LOCK_NAME);
    }

    @Test
    void configuresJdbcLockProviderAndResolvesTaskPropertiesWithDefaults() throws Exception {
        assertThat(lockProvider).isInstanceOf(JdbcTemplateLockProvider.class);
        Method method = LogRetentionScheduler.class.getMethod("purgeExpiredLogs");
        SchedulerLock lock = method.getAnnotation(SchedulerLock.class);
        assertThat(lock).isNotNull();
        assertThat(environment.resolvePlaceholders(lock.lockAtMostFor())).isEqualTo("10m");
        assertThat(environment.resolvePlaceholders(lock.lockAtLeastFor())).isEqualTo("1m");
        assertThat(environment.getProperty("app.scheduling.log-retention.lock-at-most-for"))
                .isEqualTo("10m");
        assertThat(environment.getProperty("app.scheduling.log-retention.lock-at-least-for"))
                .isEqualTo("1m");

        Integer shedlockTable = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = 'public' AND table_name = 'shedlock'",
                Integer.class);
        assertThat(shedlockTable).isEqualTo(1);
    }

    @Test
    void twoIndependentProvidersDoNotRunSameLockedTaskConcurrentlyAndNextAcquiresAfterRelease()
            throws Exception {
        LockingTaskExecutor executorA = executorWithIndependentProvider();
        LockingTaskExecutor executorB = executorWithIndependentProvider();
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        AtomicInteger executions = new AtomicInteger();
        LockConfiguration lockConfiguration = lockConfiguration();

        Thread first = new Thread(() -> executorA.executeWithLock((Runnable) () -> {
            executions.incrementAndGet();
            firstStarted.countDown();
            try {
                releaseFirst.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }, lockConfiguration));
        first.start();

        try {
            assertThat(firstStarted.await(10, TimeUnit.SECONDS)).isTrue();

            executorB.executeWithLock(
                    (Runnable) executions::incrementAndGet, lockConfiguration());

            assertThat(executions).hasValue(1);
            Integer rows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM shedlock WHERE name = ?", Integer.class, LOCK_NAME);
            assertThat(rows).isEqualTo(1);
            String lockedBy = jdbcTemplate.queryForObject(
                    "SELECT locked_by FROM shedlock WHERE name = ?", String.class, LOCK_NAME);
            assertThat(lockedBy).isNotBlank();
        } finally {
            releaseFirst.countDown();
            first.join(10_000);
        }
        assertThat(first.isAlive()).isFalse();

        executorB.executeWithLock(
                (Runnable) executions::incrementAndGet, lockConfiguration());

        assertThat(executions).hasValue(2);
    }

    private LockingTaskExecutor executorWithIndependentProvider() {
        LockProvider provider = new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(new JdbcTemplate(dataSource))
                        .usingDbTime()
                        .build());
        return new DefaultLockingTaskExecutor(provider);
    }

    private static LockConfiguration lockConfiguration() {
        return new LockConfiguration(
                Instant.now(), LOCK_NAME, Duration.ofMinutes(1), Duration.ZERO);
    }
}
