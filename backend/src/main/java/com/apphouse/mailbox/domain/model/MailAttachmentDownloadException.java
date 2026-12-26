package com.apphouse.mailbox.domain.model;

/**
 * Fallo interno al descargar o almacenar un adjunto. El mensaje nunca incluye contenido ni rutas
 * sensibles.
 */
public class MailAttachmentDownloadException extends RuntimeException {

    public MailAttachmentDownloadException(String message) {
        super(message);
    }

    public MailAttachmentDownloadException(String message, Throwable cause) {
        super(message, cause);
    }
}
