package com.apphouse.authorization.domain.model;

/**
 * Operación de escritura con un rol efectivo distinto de {@code ADMIN}. Se traduce a 403.
 */
public class WriteOperationForbiddenException extends RuntimeException {

    public WriteOperationForbiddenException(String message) {
        super(message);
    }
}
