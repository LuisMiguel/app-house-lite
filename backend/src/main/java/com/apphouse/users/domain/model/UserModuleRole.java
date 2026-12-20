package com.apphouse.users.domain.model;

/**
 * Asignación de rol de un usuario sobre un módulo. Java puro.
 */
public record UserModuleRole(Long userId, Long moduleId, ModuleRole role) {

    public UserModuleRole {
        if (userId == null) {
            throw new IllegalArgumentException("User id is required");
        }
        if (moduleId == null) {
            throw new IllegalArgumentException("Module id is required");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
    }
}
