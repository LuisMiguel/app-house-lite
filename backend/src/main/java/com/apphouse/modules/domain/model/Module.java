package com.apphouse.modules.domain.model;

/**
 * Módulo del sistema. El código es un identificador estable e inmutable usado por el código.
 * Java puro: sin dependencias de framework.
 */
public record Module(
        Long id,
        String code,
        String name,
        String description,
        boolean active,
        int version) {

    public Module {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Module code must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Module name must not be blank");
        }
    }

    /**
     * Constructor compatible con la firma anterior sin versión: delega con {@code version = 0}.
     */
    public Module(Long id, String code, String name, String description, boolean active) {
        this(id, code, name, description, active, 0);
    }

    /**
     * Devuelve un módulo con los campos mutables actualizados y la versión esperada recibida,
     * conservando {@code id} y {@code code}. Valida el nombre mediante el constructor canónico.
     */
    public Module withDetails(
            String newName, String newDescription, boolean newActive, int newVersion) {
        return new Module(id, code, newName, newDescription, newActive, newVersion);
    }
}
