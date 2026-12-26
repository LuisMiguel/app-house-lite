package com.apphouse.mailbox.domain.model;

/**
 * Adjunto no encontrado o fuera del alcance visible del actor.
 */
public class MailAttachmentNotFoundException extends RuntimeException {

    public MailAttachmentNotFoundException(String message) {
        super(message);
    }
}
