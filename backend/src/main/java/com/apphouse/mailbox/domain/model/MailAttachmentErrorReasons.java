package com.apphouse.mailbox.domain.model;

/**
 * Códigos estables de motivo de error de un adjunto almacenados en
 * {@code mail_attachment.error_reason}. No contienen contenido del adjunto.
 */
public interface MailAttachmentErrorReasons {

    String GMAIL_DOWNLOAD_FAILED = "GMAIL_DOWNLOAD_FAILED";
    String GMAIL_AUTH_REJECTED = "GMAIL_AUTH_REJECTED";
    String TOKEN_UNAVAILABLE = "TOKEN_UNAVAILABLE";
    String SIZE_LIMIT_EXCEEDED = "SIZE_LIMIT_EXCEEDED";
    String STORAGE_FAILED = "STORAGE_FAILED";
    String DOWNLOAD_TIMEOUT = "DOWNLOAD_TIMEOUT";
    String DOWNLOAD_CANCELLED = "DOWNLOAD_CANCELLED";
}
