package com.apphouse.users.domain.model;

/**
 * Excepción de dominio para una denegación explícita de acceso a la administración de usuarios.
 */
public class UserAccessDeniedException extends RuntimeException {

    public UserAccessDeniedException(String message) {
        super(message);
    }
}
