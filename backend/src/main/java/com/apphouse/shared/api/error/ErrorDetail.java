package com.apphouse.shared.api.error;

/**
 * Detalle de error asociado a un campo.
 */
public record ErrorDetail(String field, String message) {
}
