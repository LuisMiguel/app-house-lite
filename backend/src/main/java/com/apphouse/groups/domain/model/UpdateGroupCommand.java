package com.apphouse.groups.domain.model;

/**
 * Comando inmutable para modificar nombre y descripción de un grupo con la versión esperada.
 */
public record UpdateGroupCommand(String name, String description, int version) {
}
