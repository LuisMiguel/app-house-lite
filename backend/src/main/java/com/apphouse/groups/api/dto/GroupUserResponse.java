package com.apphouse.groups.api.dto;

/**
 * Representación pública de un usuario dentro del listado de usuarios de un grupo.
 */
public record GroupUserResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        String status) {
}
