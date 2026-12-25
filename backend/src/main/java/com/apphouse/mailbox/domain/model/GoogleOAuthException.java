package com.apphouse.mailbox.domain.model;

/**
 * Fallo de red, HTTP o de respuesta al contactar con las APIs OAuth2/OpenID de Google.
 */
public class GoogleOAuthException extends RuntimeException {

    public GoogleOAuthException(String message) {
        super(message);
    }

    public GoogleOAuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
