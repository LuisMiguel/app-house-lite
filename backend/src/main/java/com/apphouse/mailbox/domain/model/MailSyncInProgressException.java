package com.apphouse.mailbox.domain.model;

/**
 * Ya hay una sincronización en curso para la cuenta de correo solicitada.
 */
public class MailSyncInProgressException extends RuntimeException {

    public MailSyncInProgressException(String message) {
        super(message);
    }
}
