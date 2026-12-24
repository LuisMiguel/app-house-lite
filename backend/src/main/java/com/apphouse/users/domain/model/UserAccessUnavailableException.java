package com.apphouse.users.domain.model;

/**
 * Excepción de dominio para un recurso de administración de usuarios no disponible (sin rol,
 * sin grupo visible o fuera del subárbol del actor). Se traduce a 404.
 */
public class UserAccessUnavailableException extends RuntimeException {

    public UserAccessUnavailableException(String message) {
        super(message);
    }
}
