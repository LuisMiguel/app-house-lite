package com.apphouse.mailbox.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.port.out.MailSyncLock;
import com.apphouse.support.PostgresTestSupport;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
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
        "app.initial-admin-email=mail-lock-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class MailSyncLockAdapterIntegrationTest extends PostgresTestSupport {

    private static final long ACCOUNT_ID = 7L;
    private static final long OTHER_ACCOUNT_ID = 8L;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;
    private MailSyncLockAdapter lockAdapter;

    @BeforeEach
    void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
        cleanLocks();
        LockProvider lockProvider = new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(jdbcTemplate)
                        .usingDbTime()
                        .build());
        lockAdapter = new MailSyncLockAdapter(
                lockProvider, jdbcTemplate, Duration.ofMinutes(5), Duration.ZERO);
    }

    @AfterEach
    void tearDown() {
        cleanLocks();
    }

    @Test
    void locksAreMutuallyExclusivePerAccountAndReleasedOnClose() {
        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isFalse();

        Optional<MailSyncLock> first = lockAdapter.tryLock(ACCOUNT_ID);
        assertThat(first).isPresent();
        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isTrue();
        assertThat(lockAdapter.tryLock(ACCOUNT_ID)).isEmpty();

        Optional<MailSyncLock> other = lockAdapter.tryLock(OTHER_ACCOUNT_ID);
        assertThat(other).isPresent();
        assertThat(lockAdapter.isLocked(OTHER_ACCOUNT_ID)).isTrue();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT name, lock_until > CURRENT_TIMESTAMP AS active, "
                        + "lock_until > locked_at + interval '4 minutes' AS at_most_for "
                        + "FROM shedlock WHERE name = ?",
                MailSyncLockAdapter.lockName(ACCOUNT_ID));
        assertThat(row.get("name")).isEqualTo("mail-sync-7");
        assertThat(row.get("active")).isEqualTo(true);
        assertThat(row.get("at_most_for")).isEqualTo(true);

        first.get().close();
        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isFalse();
        assertThat(lockAdapter.isLocked(OTHER_ACCOUNT_ID)).isTrue();

        Optional<MailSyncLock> reacquired = lockAdapter.tryLock(ACCOUNT_ID);
        assertThat(reacquired).isPresent();
        first.get().close();
        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isTrue();
        reacquired.get().close();
        reacquired.get().close();
        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isFalse();
        other.get().close();
        assertThat(lockAdapter.isLocked(OTHER_ACCOUNT_ID)).isFalse();
    }

    @Test
    void expiredLockIsNotReportedAsLockedAndCanBeReacquired() {
        Optional<MailSyncLock> lock = lockAdapter.tryLock(ACCOUNT_ID);
        assertThat(lock).isPresent();
        jdbcTemplate.update(
                "UPDATE shedlock SET lock_until = CURRENT_TIMESTAMP - interval '1 second' "
                        + "WHERE name = ?",
                MailSyncLockAdapter.lockName(ACCOUNT_ID));

        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isFalse();
        Optional<MailSyncLock> reacquired = lockAdapter.tryLock(ACCOUNT_ID);
        assertThat(reacquired).isPresent();
        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isTrue();
        reacquired.get().close();
        lock.get().close();
        assertThat(lockAdapter.isLocked(ACCOUNT_ID)).isFalse();
    }

    @Test
    void validatesConstructorAndAccountArguments() {
        assertThat(MailSyncLockAdapter.lockName(123L)).isEqualTo("mail-sync-123");
        assertThatThrownBy(() -> new MailSyncLockAdapter(
                null, jdbcTemplate, Duration.ofMinutes(1), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("LockProvider");
        assertThatThrownBy(() -> new MailSyncLockAdapter(
                org.mockito.Mockito.mock(LockProvider.class), null,
                Duration.ofMinutes(1), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JdbcTemplate");
        assertThatThrownBy(() -> new MailSyncLockAdapter(
                org.mockito.Mockito.mock(LockProvider.class), jdbcTemplate,
                null, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockAtMostFor");
        assertThatThrownBy(() -> new MailSyncLockAdapter(
                org.mockito.Mockito.mock(LockProvider.class), jdbcTemplate,
                Duration.ZERO, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockAtMostFor");
        assertThatThrownBy(() -> new MailSyncLockAdapter(
                org.mockito.Mockito.mock(LockProvider.class), jdbcTemplate,
                Duration.ofMinutes(1), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockAtLeastFor");
        assertThatThrownBy(() -> new MailSyncLockAdapter(
                org.mockito.Mockito.mock(LockProvider.class), jdbcTemplate,
                Duration.ofMinutes(1), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockAtLeastFor");
        assertThatThrownBy(() -> lockAdapter.tryLock(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Mail account id is required");
        assertThatThrownBy(() -> lockAdapter.isLocked(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Mail account id is required");
    }

    private void cleanLocks() {
        jdbcTemplate.update("DELETE FROM shedlock WHERE name LIKE 'mail-sync-%'");
    }
}
