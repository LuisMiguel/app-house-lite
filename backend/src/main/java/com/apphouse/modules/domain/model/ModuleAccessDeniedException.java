package com.apphouse.modules.domain.model;

/**
 * Excepción de dominio cuando el usuario autenticado no tiene acceso a la operación solicitada.
 * El motivo es interno y no se expone al cliente.
 */
public class ModuleAccessDeniedException extends RuntimeException {

    public ModuleAccessDeniedException(String message) {
        super(message);
    }
}
