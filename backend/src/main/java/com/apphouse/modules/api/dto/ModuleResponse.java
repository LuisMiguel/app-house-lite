package com.apphouse.modules.api.dto;

/**
 * Representación pública de un módulo del catálogo.
 */
public record ModuleResponse(
        Long id,
        String code,
        String name,
        String description,
        boolean active,
        int version) {
}
