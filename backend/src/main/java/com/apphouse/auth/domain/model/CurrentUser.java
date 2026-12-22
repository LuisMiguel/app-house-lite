package com.apphouse.auth.domain.model;

/**
 * Vista de dominio del usuario autenticado actual con su grupo resuelto, si existe.
 */
public record CurrentUser(
        String email,
        String firstName,
        String lastName,
        Long groupId,
        String groupName) {
}
