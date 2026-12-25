package com.apphouse.users.domain.model;

/**
 * Excepción de dominio para un usuario inexistente. Se traduce a 404.
 */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String message) {
        super(message);
    }
}
