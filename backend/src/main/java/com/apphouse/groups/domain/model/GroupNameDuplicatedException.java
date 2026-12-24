package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio cuando ya existe un grupo con el mismo nombre entre hermanos.
 */
public class GroupNameDuplicatedException extends RuntimeException {

    public GroupNameDuplicatedException(String message) {
        super(message);
    }
}
