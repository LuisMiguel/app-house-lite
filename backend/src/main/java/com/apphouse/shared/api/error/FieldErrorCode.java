package com.apphouse.shared.api.error;

/**
 * Códigos estables de los errores de validación asociados a un campo (HTTP 400).
 */
public enum FieldErrorCode {
    REQUIRED,
    SIZE,
    PATTERN,
    INVALID_VALUE
}
