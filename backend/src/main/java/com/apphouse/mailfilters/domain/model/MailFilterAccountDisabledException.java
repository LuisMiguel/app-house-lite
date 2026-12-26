package com.apphouse.mailfilters.domain.model;

/**
 * No se puede activar un filtro cuya cuenta está deshabilitada.
 */
public class MailFilterAccountDisabledException extends RuntimeException {

    public MailFilterAccountDisabledException(String message) {
        super(message);
    }
}
