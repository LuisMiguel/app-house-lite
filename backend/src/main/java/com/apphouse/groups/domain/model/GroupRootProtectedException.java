package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio cuando se intenta mover o eliminar el grupo raíz.
 */
public class GroupRootProtectedException extends RuntimeException {

    public GroupRootProtectedException(String message) {
        super(message);
    }
}
