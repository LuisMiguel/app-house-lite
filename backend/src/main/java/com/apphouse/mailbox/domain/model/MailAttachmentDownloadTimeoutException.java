package com.apphouse.mailbox.domain.model;

/**
 * La descarga de un adjunto bajo demanda superó el tiempo máximo configurable.
 */
public class MailAttachmentDownloadTimeoutException extends RuntimeException {

    public MailAttachmentDownloadTimeoutException(String message) {
        super(message);
    }

    public MailAttachmentDownloadTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
