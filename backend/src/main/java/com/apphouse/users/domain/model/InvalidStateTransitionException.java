package com.apphouse.users.domain.model;

/**
 * Excepción de dominio para una transición de estado de usuario no permitida.
 */
public class InvalidStateTransitionException extends RuntimeException {

    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
