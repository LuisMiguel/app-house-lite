package com.apphouse.users.domain.model;

/**
 * Excepción de dominio cuando la operación dejaría el módulo {@code users} sin ningún
 * administrador aprobado. Se traduce a 409 {@code LAST_ADMIN_PROTECTED}.
 */
public class LastAdminProtectedException extends RuntimeException {

    public LastAdminProtectedException(String message) {
        super(message);
    }
}
