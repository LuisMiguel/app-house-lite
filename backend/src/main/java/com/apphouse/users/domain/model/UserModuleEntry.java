package com.apphouse.users.domain.model;

/**
 * Entrada de módulo en el detalle de un usuario: código, nombre y rol efectivo.
 */
public record UserModuleEntry(String code, String name, ModuleRole role) {

    public UserModuleEntry {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Module code must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Module name must not be blank");
        }
        if (role == null) {
            throw new IllegalArgumentException("Module role must not be null");
        }
    }
}
