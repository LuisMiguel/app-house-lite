package com.apphouse.mailbox.domain.model;

/**
 * El email obtenido de Gmail ya está registrado en otra cuenta de correo.
 */
public class MailAccountEmailDuplicatedException extends RuntimeException {

    public MailAccountEmailDuplicatedException(String message) {
        super(message);
    }
}
