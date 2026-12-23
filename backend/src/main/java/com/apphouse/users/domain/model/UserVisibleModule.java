package com.apphouse.users.domain.model;

/**
 * Módulo visible del usuario junto con su rol. Java puro.
 */
public record UserVisibleModule(
        Long id,
        String code,
        String name,
        String description,
        boolean active,
        int version,
        ModuleRole role) {
}
