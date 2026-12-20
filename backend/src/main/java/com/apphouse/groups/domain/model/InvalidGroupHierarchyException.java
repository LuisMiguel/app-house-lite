package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio para una jerarquía de grupos inválida (ciclo o padre ausente).
 */
public class InvalidGroupHierarchyException extends RuntimeException {

    public InvalidGroupHierarchyException(String message) {
        super(message);
    }
}
