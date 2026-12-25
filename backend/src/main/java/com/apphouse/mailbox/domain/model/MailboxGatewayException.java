package com.apphouse.mailbox.domain.model;

/**
 * Fallo al consultar la API de Gmail a través de {@code MailboxGateway}.
 */
public class MailboxGatewayException extends RuntimeException {

    public MailboxGatewayException(String message) {
        super(message);
    }

    public MailboxGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
