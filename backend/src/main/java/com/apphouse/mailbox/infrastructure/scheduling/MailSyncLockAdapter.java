package com.apphouse.mailbox.infrastructure.scheduling;

import com.apphouse.mailbox.domain.port.out.MailSyncLock;
import com.apphouse.mailbox.domain.port.out.MailSyncLockPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Adaptador ShedLock del puerto {@link MailSyncLockPort}. Usa un bloqueo inmediato y no bloqueante
 * por cuenta ({@code mail-sync-<accountId>}) y consulta {@code shedlock} con la hora de la base de
 * datos para {@link #isLocked(Long)}.
 */
public class MailSyncLockAdapter implements MailSyncLockPort {

    static final String LOCK_NAME_PREFIX = "mail-sync-";
    private static final String LOCK_ACTIVE_SQL =
            "SELECT COUNT(*) FROM shedlock WHERE name = ? AND lock_until > CURRENT_TIMESTAMP";

    private final LockProvider lockProvider;
    private final JdbcTemplate jdbcTemplate;
    private final Duration lockAtMostFor;
    private final Duration lockAtLeastFor;

    public MailSyncLockAdapter(
            LockProvider lockProvider,
            JdbcTemplate jdbcTemplate,
            Duration lockAtMostFor,
            Duration lockAtLeastFor) {
        if (lockProvider == null) {
            throw new IllegalArgumentException("LockProvider is required");
        }
        if (jdbcTemplate == null) {
            throw new IllegalArgumentException("JdbcTemplate is required");
        }
        if (lockAtMostFor == null || lockAtMostFor.isZero() || lockAtMostFor.isNegative()) {
            throw new IllegalArgumentException("Mail sync lockAtMostFor must be a positive duration");
        }
        if (lockAtLeastFor == null || lockAtLeastFor.isNegative()) {
            throw new IllegalArgumentException(
                    "Mail sync lockAtLeastFor must be a non-negative duration");
        }
        this.lockProvider = lockProvider;
        this.jdbcTemplate = jdbcTemplate;
        this.lockAtMostFor = lockAtMostFor;
        this.lockAtLeastFor = lockAtLeastFor;
    }

    @Override
    public Optional<MailSyncLock> tryLock(Long accountId) {
        if (accountId == null) {
            throw new IllegalArgumentException("Mail account id is required to acquire a sync lock");
        }
        LockConfiguration configuration = new LockConfiguration(
                Instant.now(), lockName(accountId), lockAtMostFor, lockAtLeastFor);
        return lockProvider.lock(configuration).map(MailSyncLockAdapter::idempotentLock);
    }

    @Override
    public boolean isLocked(Long accountId) {
        if (accountId == null) {
            throw new IllegalArgumentException("Mail account id is required to query a sync lock");
        }
        Integer active = jdbcTemplate.queryForObject(
                LOCK_ACTIVE_SQL, Integer.class, lockName(accountId));
        return active != null && active > 0;
    }

    static String lockName(Long accountId) {
        return LOCK_NAME_PREFIX + accountId;
    }

    private static MailSyncLock idempotentLock(SimpleLock simpleLock) {
        AtomicBoolean closed = new AtomicBoolean(false);
        return () -> {
            if (closed.compareAndSet(false, true)) {
                simpleLock.unlock();
            }
        };
    }
}
