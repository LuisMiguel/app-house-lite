package com.apphouse.auth.domain.model;

/**
 * Denegación de acceso del dominio auth. El motivo es interno y no se expone al cliente.
 */
public class AuthAccessDeniedException extends RuntimeException {

    private final AccessDenialReason reason;

    public AuthAccessDeniedException(AccessDenialReason reason) {
        super("Access denied: " + reason);
        this.reason = reason;
    }

    public AccessDenialReason reason() {
        return reason;
    }
}
