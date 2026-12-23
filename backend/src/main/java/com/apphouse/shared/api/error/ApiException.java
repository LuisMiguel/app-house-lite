package com.apphouse.shared.api.error;

import java.util.Objects;

/**
 * Excepción de API que porta un {@link ErrorCode} sin acoplar {@code shared} a los dominios.
 * Los controladores la usan para traducir excepciones de dominio a errores estables.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public ApiException(ErrorCode errorCode) {
        super(Objects.requireNonNull(errorCode, "errorCode must not be null").message());
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
