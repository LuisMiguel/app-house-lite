package com.apphouse.mailfilters.domain.model;

/**
 * La expresión regular del asunto no es válida o excede la longitud máxima configurada.
 */
public class InvalidRegexException extends RuntimeException {

    public InvalidRegexException(String message) {
        super(message);
    }
}
