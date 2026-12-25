package com.apphouse.authorization.domain.model;

/**
 * Módulo inexistente, inactivo, con rol {@code NO_ACCESS} o sin fila de rol. Se traduce a 404.
 */
public class ModuleInaccessibleException extends RuntimeException {

    public ModuleInaccessibleException(String message) {
        super(message);
    }
}
