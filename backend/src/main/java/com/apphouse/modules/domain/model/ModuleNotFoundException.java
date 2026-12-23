package com.apphouse.modules.domain.model;

/**
 * Excepción de dominio cuando el módulo solicitado no existe.
 */
public class ModuleNotFoundException extends RuntimeException {

    public ModuleNotFoundException(String code) {
        super("Module not found: " + code);
    }
}
