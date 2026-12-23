package com.apphouse.shared.api.error;

import java.time.Instant;
import java.util.List;

/**
 * Modelo de error estructurado de la API.
 */
public record ErrorResponse(
        int status,
        String code,
        String message,
        List<ErrorDetail> details,
        List<FieldErrorDetail> fieldErrors,
        Instant timestamp,
        String path) {

    public ErrorResponse {
        details = details == null ? List.of() : List.copyOf(details);
        fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }
}
