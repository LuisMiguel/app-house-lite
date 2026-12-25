package com.apphouse.mailbox.domain.model;

/**
 * Estados de una cuenta de correo del módulo {@code mailbox}. Java puro.
 *
 * <p>{@code PENDING_AUTH} y {@code DISABLED} no se usan para sincronizar; {@code ERROR}
 * conserva el token y admite reconexión; {@code DISABLED} solo se alcanza por modificación
 * manual.</p>
 */
public enum MailAccountStatus {
    PENDING_AUTH,
    CONNECTED,
    ERROR,
    DISABLED
}
