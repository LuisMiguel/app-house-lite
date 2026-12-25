package com.apphouse.mailbox.domain.model;

/**
 * Resultado cerrado del callback OAuth2 de una cuenta de correo, usado en la redirección fija.
 */
public enum OAuthResult {
    CONNECTED,
    DENIED,
    ERROR
}
