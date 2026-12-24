package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio cuando el destino de un movimiento queda fuera del subárbol visible.
 */
public class GroupMoveOutOfScopeException extends RuntimeException {

    public GroupMoveOutOfScopeException(String message) {
        super(message);
    }
}
