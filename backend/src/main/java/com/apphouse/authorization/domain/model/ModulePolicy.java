package com.apphouse.authorization.domain.model;

import com.apphouse.users.domain.model.ModuleRole;

/**
 * Regla de seguridad por módulo y operación. {@code modules} es global (catálogo sin elementos de
 * grupo); el resto de módulos (incluidos {@code users}, {@code groups}, {@code access-logs} y los
 * futuros) se limitan al subárbol de grupos del actor. Lectura permitida a {@code READER}/{@code
 * ADMIN}; escritura solo a {@code ADMIN}. Java puro.
 */
public class ModulePolicy {

    private static final String GLOBAL_MODULE_CODE = "modules";

    public ScopeType scopeTypeFor(String moduleCode) {
        return GLOBAL_MODULE_CODE.equals(moduleCode)
                ? ScopeType.GLOBAL
                : ScopeType.GROUP_SUBTREE;
    }

    public boolean allows(ModuleOperation operation, ModuleRole role) {
        if (operation == null || role == null) {
            return false;
        }
        return switch (operation) {
            case READ -> role == ModuleRole.READER || role == ModuleRole.ADMIN;
            case WRITE -> role == ModuleRole.ADMIN;
        };
    }
}
