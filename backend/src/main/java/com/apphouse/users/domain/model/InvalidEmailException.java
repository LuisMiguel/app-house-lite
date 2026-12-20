package com.apphouse.users.domain.model;

/**
 * Excepción de dominio para un email ausente o con formato inválido.
 */
public class InvalidEmailException extends RuntimeException {

    public InvalidEmailException(String message) {
        super(message);
    }
}
