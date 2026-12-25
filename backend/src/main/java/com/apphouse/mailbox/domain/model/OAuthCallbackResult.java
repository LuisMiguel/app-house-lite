package com.apphouse.mailbox.domain.model;

/**
 * Resultado del callback OAuth2: código cerrado, cuenta afectada (o nula si el {@code state} no
 * era válido) y URL fija de redirección al frontend.
 */
public record OAuthCallbackResult(OAuthResult result, Long accountId, String redirectUrl) {
}
