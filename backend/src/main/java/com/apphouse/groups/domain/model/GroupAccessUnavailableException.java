package com.apphouse.groups.domain.model;

/**
 * Excepción de dominio cuando el acceso a un grupo no está disponible: grupo inexistente o fuera
 * del subárbol visible, sin rol o {@code NO_ACCESS} sobre el módulo de grupos, o usuario sin
 * grupo asignado. La API la traduce a 404 para no revelar la existencia de grupos ajenos.
 */
public class GroupAccessUnavailableException extends RuntimeException {

    public GroupAccessUnavailableException(String message) {
        super(message);
    }
}
