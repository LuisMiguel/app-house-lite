package com.apphouse.mailbox.domain.port.out;

/**
 * Bloqueo distribuido por cuenta para sincronización. Java puro.
 */
public interface MailSyncLock {

    /**
     * Libera el bloqueo. Es idempotente.
     */
    void close();
}
