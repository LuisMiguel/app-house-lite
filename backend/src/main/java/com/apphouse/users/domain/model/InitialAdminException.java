package com.apphouse.users.domain.model;

/**
 * Excepción de dominio para errores de configuración o conflictos del administrador inicial.
 */
public class InitialAdminException extends RuntimeException {

    public InitialAdminException(String message) {
        super(message);
    }
}
