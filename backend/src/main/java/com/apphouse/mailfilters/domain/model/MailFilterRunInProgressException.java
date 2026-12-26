package com.apphouse.mailfilters.domain.model;

/**
 * Ya hay una ejecución en curso para el filtro de correo.
 */
public class MailFilterRunInProgressException extends RuntimeException {

    public MailFilterRunInProgressException(String message) {
        super(message);
    }
}
