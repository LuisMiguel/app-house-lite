package com.apphouse.mailfilters.domain.model;

/**
 * Error de validación del cambio de contraseña de procesado de un filtro. Nunca incluye el valor
 * de la contraseña en el mensaje.
 */
public class InvalidProcessorPasswordChangeException extends RuntimeException {

    public InvalidProcessorPasswordChangeException(String message) {
        super(message);
    }
}
