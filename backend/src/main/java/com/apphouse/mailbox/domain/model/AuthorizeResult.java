package com.apphouse.mailbox.domain.model;

/**
 * URL de consentimiento de Google para conectar una cuenta de correo.
 */
public record AuthorizeResult(String authorizationUrl) {
}
