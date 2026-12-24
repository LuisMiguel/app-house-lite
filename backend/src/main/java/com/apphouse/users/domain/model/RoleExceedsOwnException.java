package com.apphouse.users.domain.model;

/**
 * Excepción de dominio cuando un actor intenta conceder o modificar un rol superior al propio en un
 * módulo. Se traduce a 403 {@code ROLE_EXCEEDS_OWN}.
 */
public class RoleExceedsOwnException extends RuntimeException {

    public RoleExceedsOwnException(String message) {
        super(message);
    }
}
