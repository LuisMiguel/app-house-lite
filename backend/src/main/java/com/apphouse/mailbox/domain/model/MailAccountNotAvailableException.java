package com.apphouse.mailbox.domain.model;

/**
 * La cuenta propietaria del adjunto no está conectada y se necesita recuperar el contenido de
 * Gmail.
 */
public class MailAccountNotAvailableException extends RuntimeException {

    public MailAccountNotAvailableException(String message) {
        super(message);
    }
}
