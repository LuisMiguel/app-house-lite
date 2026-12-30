package com.apphouse.mailbox.domain.model;

/**
 * Comando inmutable para crear una cuenta de correo pendiente de autorización en un grupo. El email
 * es obligatorio y la descripción opcional.
 */
public record CreateMailAccountCommand(
        String name, String email, String description, Long groupId) {
}
