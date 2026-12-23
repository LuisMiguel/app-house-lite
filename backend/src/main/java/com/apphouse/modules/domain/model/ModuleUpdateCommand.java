package com.apphouse.modules.domain.model;

/**
 * Comando inmutable para modificar un módulo: nombre, descripción, estado activo y versión
 * esperada. El código del módulo no forma parte del comando y nunca se modifica.
 */
public record ModuleUpdateCommand(
        String name,
        String description,
        boolean active,
        int version) {
}
