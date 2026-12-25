package com.apphouse.mailbox.domain.port.out;

import java.util.Optional;

/**
 * Puerto de bloqueo distribuido de la sincronización por cuenta.
 */
public interface MailSyncLockPort {

    Optional<MailSyncLock> tryLock(Long accountId);

    boolean isLocked(Long accountId);
}
