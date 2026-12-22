package com.apphouse.auth.domain.model;

/**
 * Motivo interno de un acceso denegado. Nunca se expone en la respuesta al cliente.
 */
public enum AccessDenialReason {
    EMAIL_NOT_VERIFIED,
    DOMAIN_NOT_ALLOWED,
    PROFILE_INCOMPLETE,
    USER_PENDING,
    USER_REJECTED,
    USER_DISABLED
}
