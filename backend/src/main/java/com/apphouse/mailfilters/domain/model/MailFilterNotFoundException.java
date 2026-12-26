package com.apphouse.mailfilters.domain.model;

/**
 * El filtro de correo no existe o está eliminado lógicamente.
 */
public class MailFilterNotFoundException extends RuntimeException {

    public MailFilterNotFoundException(String message) {
        super(message);
    }
}
