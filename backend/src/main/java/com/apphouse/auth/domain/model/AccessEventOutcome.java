package com.apphouse.auth.domain.model;

/**
 * Resultado de un intento de acceso.
 */
public enum AccessEventOutcome {
    SUCCESS,
    DENIED,
    FAILED,
    LOGOUT
}
