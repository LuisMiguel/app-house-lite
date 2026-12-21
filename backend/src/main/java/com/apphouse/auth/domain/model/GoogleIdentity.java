package com.apphouse.auth.domain.model;

/**
 * Identidad obtenida de los claims verificados de Google (OIDC). Java puro.
 *
 * <p>Los campos pueden venir nulos o vacíos si Google no envía el claim; la validación
 * (email verificado, dominio permitido y perfil completo) corresponde al caso de uso.</p>
 */
public record GoogleIdentity(
        String email,
        String firstName,
        String lastName,
        boolean emailVerified,
        String subject) {
}
