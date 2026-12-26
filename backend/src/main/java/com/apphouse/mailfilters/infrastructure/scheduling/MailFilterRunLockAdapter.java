package com.apphouse.mailfilters.infrastructure.scheduling;

import com.apphouse.mailfilters.domain.port.out.MailFilterRunLock;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLockPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;

/**
 * Adaptador ShedLock del puerto {@link MailFilterRunLockPort}. Usa un bloqueo no bloqueante por
 * filtro ({@code mail-filter-run-<filterId>}) con duraciones configurables; {@code close()} es
 * idempotente. No expone {@code isLocked}: el resumen del filtro se apoya en runs sin finalizar.
 */
public class MailFilterRunLockAdapter implements MailFilterRunLockPort {

    static final String LOCK_NAME_PREFIX = "mail-filter-run-";

    private final LockProvider lockProvider;
    private final Duration lockAtMostFor;
    private final Duration lockAtLeastFor;

    public MailFilterRunLockAdapter(
            LockProvider lockProvider,
            Duration lockAtMostFor,
            Duration lockAtLeastFor) {
        if (lockProvider == null) {
            throw new IllegalArgumentException("LockProvider is required");
        }
        if (lockAtMostFor == null || lockAtMostFor.isZero() || lockAtMostFor.isNegative()) {
            throw new IllegalArgumentException(
                    "Mail filter run lockAtMostFor must be a positive duration");
        }
        if (lockAtLeastFor == null || lockAtLeastFor.isNegative()) {
            throw new IllegalArgumentException(
                    "Mail filter run lockAtLeastFor must be a non-negative duration");
        }
        this.lockProvider = lockProvider;
        this.lockAtMostFor = lockAtMostFor;
        this.lockAtLeastFor = lockAtLeastFor;
    }

    @Override
    public Optional<MailFilterRunLock> tryLock(Long filterId) {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter id is required to acquire a run lock");
        }
        LockConfiguration configuration = new LockConfiguration(
                Instant.now(), lockName(filterId), lockAtMostFor, lockAtLeastFor);
        return lockProvider.lock(configuration).map(MailFilterRunLockAdapter::idempotentLock);
    }

    static String lockName(Long filterId) {
        return LOCK_NAME_PREFIX + filterId;
    }

    private static MailFilterRunLock idempotentLock(SimpleLock simpleLock) {
        AtomicBoolean closed = new AtomicBoolean(false);
        return () -> {
            if (closed.compareAndSet(false, true)) {
                simpleLock.unlock();
            }
        };
    }
}
