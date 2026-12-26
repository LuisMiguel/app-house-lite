package com.apphouse.mailfilters.domain.model;

/**
 * La periodicidad del filtro es inferior al mínimo configurado.
 */
public class InvalidPeriodicityException extends RuntimeException {

    public InvalidPeriodicityException(String message) {
        super(message);
    }
}
