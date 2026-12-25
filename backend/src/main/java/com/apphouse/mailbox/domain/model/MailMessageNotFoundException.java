package com.apphouse.mailbox.domain.model;

/**
 * Correo sincronizado no encontrado o fuera del alcance visible del actor.
 */
public class MailMessageNotFoundException extends RuntimeException {

    public MailMessageNotFoundException(String message) {
        super(message);
    }
}
