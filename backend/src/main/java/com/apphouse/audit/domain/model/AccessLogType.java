package com.apphouse.audit.domain.model;

/**
 * Tipos de evento registrados en {@code access_log}. Códigos estables expuestos por la API.
 */
public enum AccessLogType {
    LOGIN_OK,
    LOGIN_DENIED_PENDING,
    LOGIN_DENIED_REJECTED,
    LOGIN_DENIED_DISABLED,
    LOGIN_DENIED_DOMAIN,
    LOGIN_DENIED_EMAIL_NOT_VERIFIED,
    LOGIN_FAILED,
    LOGOUT
}
