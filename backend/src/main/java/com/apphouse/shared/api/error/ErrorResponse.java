package com.apphouse.shared.api.error;

import java.time.Instant;
import java.util.List;

/**
 * Modelo de error estructurado de la API.
 */
public record ErrorResponse(
        String code,
        String message,
        List<ErrorDetail> details,
        Instant timestamp,
        String path) {
}
