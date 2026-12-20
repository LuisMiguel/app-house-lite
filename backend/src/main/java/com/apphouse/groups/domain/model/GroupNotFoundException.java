package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio cuando no se encuentra un grupo solicitado.
 */
public class GroupNotFoundException extends RuntimeException {

    public GroupNotFoundException(String message) {
        super(message);
    }
}
