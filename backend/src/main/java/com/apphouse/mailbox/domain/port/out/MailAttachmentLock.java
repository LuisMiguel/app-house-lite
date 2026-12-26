package com.apphouse.mailbox.domain.port.out;

/**
 * Bloqueo distribuido de un adjunto o cuenta para coordinar descargas y purgas. Java puro.
 */
public interface MailAttachmentLock {

    /**
     * Libera el bloqueo. Es idempotente.
     */
    void close();
}
