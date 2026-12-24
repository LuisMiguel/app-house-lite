package com.apphouse.users.domain.model;

/**
 * Excepción de dominio cuando un administrador intenta reducir su propio rol en el módulo
 * {@code users}. Se traduce a 409 {@code SELF_ROLE_REDUCTION_FORBIDDEN}.
 */
public class SelfRoleReductionForbiddenException extends RuntimeException {

    public SelfRoleReductionForbiddenException(String message) {
        super(message);
    }
}
