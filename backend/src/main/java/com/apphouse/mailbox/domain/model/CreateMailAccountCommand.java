package com.apphouse.mailbox.domain.model;

/**
 * Comando inmutable para crear una cuenta de correo pendiente de autorización en un grupo.
 */
public record CreateMailAccountCommand(String name, Long groupId) {
}
