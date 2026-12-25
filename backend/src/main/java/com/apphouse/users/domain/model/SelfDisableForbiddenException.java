package com.apphouse.users.domain.model;

/**
 * Excepción de dominio cuando un administrador intenta deshabilitarse a sí mismo. Se traduce a 409
 * {@code SELF_DISABLE_FORBIDDEN}.
 */
public class SelfDisableForbiddenException extends RuntimeException {

    public SelfDisableForbiddenException(String message) {
        super(message);
    }
}
