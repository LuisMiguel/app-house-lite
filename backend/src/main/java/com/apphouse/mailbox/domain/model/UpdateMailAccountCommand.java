package com.apphouse.mailbox.domain.model;

/**
 * Comando inmutable para modificar nombre y, opcionalmente, estado de una cuenta de correo con la
 * versión esperada. {@code status} nulo conserva el estado actual.
 */
public record UpdateMailAccountCommand(
        String name, MailAccountStatus status, int version) {
}
