package com.apphouse.mailfilters.domain.model;

/**
 * Ya existe un filtro no eliminado con el mismo nombre en la cuenta (sin distinguir mayúsculas).
 */
public class MailFilterNameDuplicatedException extends RuntimeException {

    public MailFilterNameDuplicatedException(String message) {
        super(message);
    }
}
