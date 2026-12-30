package com.apphouse.shared.api.error;

import java.util.List;
import java.util.Objects;

/**
 * Excepción de API que porta un {@link ErrorCode} sin acoplar {@code shared} a los dominios.
 * Los controladores la usan para traducir excepciones de dominio a errores estables y pueden
 * adjuntar errores por campo cuando la validación cruza varios campos.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<FieldErrorDetail> fieldErrors;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, List.of());
    }

    public ApiException(ErrorCode errorCode, List<FieldErrorDetail> fieldErrors) {
        super(Objects.requireNonNull(errorCode, "errorCode must not be null").message());
        this.errorCode = errorCode;
        this.fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public List<FieldErrorDetail> fieldErrors() {
        return fieldErrors;
    }
}
