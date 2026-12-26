package com.apphouse.mailfilters.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.mailfilters.domain.port.out.MailFilterRunLock;
import com.apphouse.support.PostgresTestSupport;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=mf-run-lock-it-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.mail-filters.execution.poll-cron=-"
})
class MailFilterRunLockAdapterIntegrationTest extends PostgresTestSupport {

    private static final long FILTER_ID = 7L;
    private static final long OTHER_FILTER_ID = 8L;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private MailFilterRunLockAdapter lockAdapter;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanLocks();
        LockProvider lockProvider = new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(jdbcTemplate)
                        .usingDbTime()
                        .build());
        lockAdapter = new MailFilterRunLockAdapter(
                lockProvider, Duration.ofMinutes(5), Duration.ZERO);
    }

    @AfterEach
    void tearDown() {
        cleanLocks();
    }

    @Test
    void locksAreMutuallyExclusivePerFilterAndReleasedIdempotently() {
        Optional<MailFilterRunLock> first = lockAdapter.tryLock(FILTER_ID);
        assertThat(first).isPresent();
        assertThat(lockAdapter.tryLock(FILTER_ID)).isEmpty();

        Optional<MailFilterRunLock> other = lockAdapter.tryLock(OTHER_FILTER_ID);
        assertThat(other).isPresent();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT name, lock_until > CURRENT_TIMESTAMP AS active, "
                        + "lock_until > locked_at + interval '4 minutes' AS at_most_for "
                        + "FROM shedlock WHERE name = ?",
                "mail-filter-run-" + FILTER_ID);
        assertThat(row.get("name")).isEqualTo("mail-filter-run-7");
        assertThat(row.get("active")).isEqualTo(true);
        assertThat(row.get("at_most_for")).isEqualTo(true);
        assertThat(isLockActive(OTHER_FILTER_ID)).isTrue();

        first.get().close();
        first.get().close();
        assertThat(isLockActive(FILTER_ID)).isFalse();
        assertThat(isLockActive(OTHER_FILTER_ID)).isTrue();

        Optional<MailFilterRunLock> reacquired = lockAdapter.tryLock(FILTER_ID);
        assertThat(reacquired).isPresent();
        assertThat(lockAdapter.tryLock(FILTER_ID)).isEmpty();
        reacquired.get().close();
        assertThat(isLockActive(FILTER_ID)).isFalse();

        Optional<MailFilterRunLock> afterRelease = lockAdapter.tryLock(FILTER_ID);
        assertThat(afterRelease).isPresent();
        assertThat(isLockActive(FILTER_ID)).isTrue();
        afterRelease.get().close();
        other.get().close();
        other.get().close();
        assertThat(isLockActive(FILTER_ID)).isFalse();
        assertThat(isLockActive(OTHER_FILTER_ID)).isFalse();
    }

    @Test
    void expiredLockCanBeReacquiredAndUnlockIsIdempotent() {
        Optional<MailFilterRunLock> lock = lockAdapter.tryLock(FILTER_ID);
        assertThat(lock).isPresent();
        jdbcTemplate.update(
                "UPDATE shedlock SET lock_until = CURRENT_TIMESTAMP - interval '1 second' "
                        + "WHERE name = ?",
                "mail-filter-run-" + FILTER_ID);
        assertThat(isLockActive(FILTER_ID)).isFalse();

        Optional<MailFilterRunLock> reacquired = lockAdapter.tryLock(FILTER_ID);
        assertThat(reacquired).isPresent();
        assertThat(isLockActive(FILTER_ID)).isTrue();
        reacquired.get().close();
        lock.get().close();
        lock.get().close();
        assertThat(isLockActive(FILTER_ID)).isFalse();
    }

    @Test
    void concurrentAcquisitionsOnPostgresAllowOnlyOneWinner() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Optional<MailFilterRunLock>> attempt = () -> {
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent lock start timed out");
                }
                return lockAdapter.tryLock(77L);
            };
            Future<Optional<MailFilterRunLock>> first = pool.submit(attempt);
            Future<Optional<MailFilterRunLock>> second = pool.submit(attempt);
            start.countDown();

            List<Optional<MailFilterRunLock>> outcomes = List.of(
                    first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            List<Optional<MailFilterRunLock>> winners = outcomes.stream()
                    .filter(Optional::isPresent)
                    .toList();
            List<Optional<MailFilterRunLock>> losers = outcomes.stream()
                    .filter(Optional::isEmpty)
                    .toList();
            assertThat(winners).hasSize(1);
            assertThat(losers).hasSize(1);
            assertThat(isLockActive(77L)).isTrue();

            MailFilterRunLock winner = winners.get(0).orElseThrow();
            winner.close();
            winner.close();
            assertThat(isLockActive(77L)).isFalse();

            Optional<MailFilterRunLock> next = lockAdapter.tryLock(77L);
            assertThat(next).isPresent();
            next.get().close();
            assertThat(isLockActive(77L)).isFalse();
        } finally {
            pool.shutdownNow();
        }
    }

    private boolean isLockActive(long filterId) {
        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM shedlock "
                        + "WHERE name = ? AND lock_until > CURRENT_TIMESTAMP",
                Integer.class,
                "mail-filter-run-" + filterId);
        return active != null && active > 0;
    }

    private void cleanLocks() {
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-filter-run-%'");
    }
}
