package com.apphouse.mailbox.domain.model;

/**
 * Estado de descarga de un adjunto de correo.
 */
public enum MailAttachmentStatus {
    NOT_DOWNLOADED,
    DOWNLOADED,
    PURGED,
    ERROR
}
