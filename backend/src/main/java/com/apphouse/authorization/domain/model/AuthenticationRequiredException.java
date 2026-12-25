package com.apphouse.authorization.domain.model;

/**
 * Sesión no válida o usuario inexistente o no {@code APPROVED}. Se traduce a 401 uniforme.
 */
public class AuthenticationRequiredException extends RuntimeException {

    public AuthenticationRequiredException(String message) {
        super(message);
    }
}
