package com.apphouse.mailbox.domain.model;

/**
 * Resultado de un intento de descarga desatendida de un adjunto.
 */
public enum MailAttachmentDownloadOutcome {
    DOWNLOADED,
    SKIPPED,
    ERROR
}
