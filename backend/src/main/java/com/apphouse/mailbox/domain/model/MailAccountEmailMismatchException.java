package com.apphouse.mailbox.domain.model;

/**
 * El email obtenido de Gmail no coincide con el ya registrado en la propia cuenta al reconectar.
 */
public class MailAccountEmailMismatchException extends RuntimeException {

    public MailAccountEmailMismatchException(String message) {
        super(message);
    }
}
