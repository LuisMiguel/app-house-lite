package com.apphouse.auth.api.dto;

/**
 * Usuario autenticado actual devuelto por {@code GET /api/v1/auth/me}. El grupo es nulo si el
 * usuario no tiene grupo o si el asignado no existe.
 */
public record MeResponse(
        String email,
        String firstName,
        String lastName,
        GroupResponse group,
        int version) {
}
