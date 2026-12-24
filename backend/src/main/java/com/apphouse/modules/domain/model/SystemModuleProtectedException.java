package com.apphouse.modules.domain.model;

/**
 * Excepción de dominio cuando se intenta desactivar un módulo del sistema.
 */
public class SystemModuleProtectedException extends RuntimeException {

    public SystemModuleProtectedException(String code) {
        super("System module cannot be deactivated: " + code);
    }
}
