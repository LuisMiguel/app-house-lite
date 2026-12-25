package com.apphouse.mailbox.domain.model;

/**
 * La cuenta de correo solicitada no existe o queda fuera del alcance del actor.
 */
public class MailAccountNotFoundException extends RuntimeException {

    public MailAccountNotFoundException(String message) {
        super(message);
    }
}
