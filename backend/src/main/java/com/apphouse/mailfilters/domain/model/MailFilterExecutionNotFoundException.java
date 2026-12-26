package com.apphouse.mailfilters.domain.model;

/**
 * No existe la ejecución del filtro para el correo solicitado.
 */
public class MailFilterExecutionNotFoundException extends RuntimeException {

    public MailFilterExecutionNotFoundException(String message) {
        super(message);
    }
}
