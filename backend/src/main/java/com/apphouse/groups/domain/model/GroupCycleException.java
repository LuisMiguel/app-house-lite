package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio para un movimiento que crearía un ciclo en la jerarquía de grupos.
 * Extiende {@link InvalidGroupHierarchyException} para mantener compatibilidad con los casos de
 * uso previos que capturaban la excepción genérica de jerarquía.
 */
public class GroupCycleException extends InvalidGroupHierarchyException {

    public GroupCycleException(String message) {
        super(message);
    }
}
