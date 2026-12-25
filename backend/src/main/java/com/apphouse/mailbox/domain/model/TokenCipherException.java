package com.apphouse.mailbox.domain.model;

/**
 * Fallo al cifrar o descifrar un token de correo; nunca incluye el contenido ni el token.
 */
public class TokenCipherException extends RuntimeException {

    public TokenCipherException(String message) {
        super(message);
    }

    public TokenCipherException(String message, Throwable cause) {
        super(message, cause);
    }
}
