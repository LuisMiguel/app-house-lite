package com.apphouse.mailbox.domain.model;

/**
 * La cuenta de correo tiene correos sincronizados o filtros y no se puede eliminar.
 */
public class MailAccountHasDataException extends RuntimeException {

    public MailAccountHasDataException(String message) {
        super(message);
    }
}
