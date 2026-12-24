package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio cuando se intenta eliminar un grupo con usuarios asignados.
 */
public class GroupHasUsersException extends RuntimeException {

    public GroupHasUsersException(String message) {
        super(message);
    }
}
