package com.apphouse.mailbox.domain.model;

/**
 * Google rechazó la autenticación o el consentimiento ({@code invalid_grant} o 401/403).
 */
public class GoogleAuthRejectedException extends RuntimeException {

    public GoogleAuthRejectedException(String message) {
        super(message);
    }

    public GoogleAuthRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
