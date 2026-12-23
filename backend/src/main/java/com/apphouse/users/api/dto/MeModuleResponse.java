package com.apphouse.users.api.dto;

/**
 * Módulo visible del usuario junto con su rol.
 */
public record MeModuleResponse(
        Long id,
        String code,
        String name,
        String description,
        boolean active,
        int version,
        String role) {
}
