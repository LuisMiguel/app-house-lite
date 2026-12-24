package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio cuando se intenta eliminar un grupo que tiene grupos hijos.
 */
public class GroupHasChildrenException extends RuntimeException {

    public GroupHasChildrenException(String message) {
        super(message);
    }
}
