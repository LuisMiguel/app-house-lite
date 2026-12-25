package com.apphouse.mailbox.domain.model;

/**
 * Transición de estado de una cuenta de correo no permitida en su estado actual.
 */
public class MailAccountInvalidStateException extends RuntimeException {

    public MailAccountInvalidStateException(String message) {
        super(message);
    }
}
