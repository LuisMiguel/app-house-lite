package com.apphouse.mailbox.domain.model;

/**
 * Comando inmutable para modificar nombre, descripción y, opcionalmente, estado de una cuenta de
 * correo con la versión esperada. El email no es modificable. {@code status} nulo conserva el estado
 * actual y {@code description} nula o en blanco borra la descripción.
 */
public record UpdateMailAccountCommand(
        String name, String description, MailAccountStatus status, int version) {
}
