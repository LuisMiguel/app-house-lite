package com.apphouse.users.domain.model;

/**
 * Comando para modificar nombre y apellidos de un usuario con la versión esperada.
 */
public record UpdateUserCommand(String firstName, String lastName, Integer version) {
}
