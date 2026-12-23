package com.apphouse.shared.api.error;

/**
 * Detalle de un error de validación asociado a un campo, con código estable traducible.
 */
public record FieldErrorDetail(String field, String code, String message) {
}
