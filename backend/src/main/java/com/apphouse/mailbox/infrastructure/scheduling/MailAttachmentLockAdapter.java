package com.apphouse.mailbox.infrastructure.scheduling;

import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;

/**
 * Adaptador ShedLock del puerto {@link MailAttachmentLockPort}. Usa bloqueos no bloqueantes por
 * cuenta ({@code mail-attachment-account-<accountId>}) y por adjunto
 * ({@code mail-attachment-<attachmentId>}); {@code close()} es idempotente.
 */
public class MailAttachmentLockAdapter implements MailAttachmentLockPort {

    static final String ACCOUNT_LOCK_PREFIX = "mail-attachment-account-";
    static final String ATTACHMENT_LOCK_PREFIX = "mail-attachment-";

    private final LockProvider lockProvider;
    private final Duration accountLockAtMostFor;
    private final Duration accountLockAtLeastFor;
    private final Duration attachmentLockAtMostFor;

    public MailAttachmentLockAdapter(
            LockProvider lockProvider,
            Duration accountLockAtMostFor,
            Duration accountLockAtLeastFor,
            Duration attachmentLockAtMostFor) {
        if (lockProvider == null) {
            throw new IllegalArgumentException("LockProvider is required");
        }
        if (accountLockAtMostFor == null
                || accountLockAtMostFor.isZero()
                || accountLockAtMostFor.isNegative()) {
            throw new IllegalArgumentException(
                    "Attachment account lockAtMostFor must be a positive duration");
        }
        if (accountLockAtLeastFor == null || accountLockAtLeastFor.isNegative()) {
            throw new IllegalArgumentException(
                    "Attachment account lockAtLeastFor must be a non-negative duration");
        }
        if (attachmentLockAtMostFor == null
                || attachmentLockAtMostFor.isZero()
                || attachmentLockAtMostFor.isNegative()) {
            throw new IllegalArgumentException(
                    "Attachment lockAtMostFor must be a positive duration");
        }
        this.lockProvider = lockProvider;
        this.accountLockAtMostFor = accountLockAtMostFor;
        this.accountLockAtLeastFor = accountLockAtLeastFor;
        this.attachmentLockAtMostFor = attachmentLockAtMostFor;
    }

    @Override
    public Optional<MailAttachmentLock> tryLockAccount(Long accountId) {
        if (accountId == null) {
            throw new IllegalArgumentException("Mail account id is required for attachment lock");
        }
        return acquire(
                accountLockName(accountId),
                accountLockAtMostFor,
                accountLockAtLeastFor);
    }

    @Override
    public Optional<MailAttachmentLock> tryLockAttachment(Long attachmentId) {
        if (attachmentId == null) {
            throw new IllegalArgumentException(
                    "Mail attachment id is required for attachment lock");
        }
        return acquire(attachmentLockName(attachmentId), attachmentLockAtMostFor, Duration.ZERO);
    }

    static String accountLockName(Long accountId) {
        return ACCOUNT_LOCK_PREFIX + accountId;
    }

    static String attachmentLockName(Long attachmentId) {
        return ATTACHMENT_LOCK_PREFIX + attachmentId;
    }

    private Optional<MailAttachmentLock> acquire(
            String lockName, Duration lockAtMostFor, Duration lockAtLeastFor) {
        LockConfiguration configuration = new LockConfiguration(
                Instant.now(), lockName, lockAtMostFor, lockAtLeastFor);
        return lockProvider.lock(configuration).map(MailAttachmentLockAdapter::idempotentLock);
    }

    private static MailAttachmentLock idempotentLock(SimpleLock simpleLock) {
        AtomicBoolean closed = new AtomicBoolean(false);
        return () -> {
            if (closed.compareAndSet(false, true)) {
                simpleLock.unlock();
            }
        };
    }
}
