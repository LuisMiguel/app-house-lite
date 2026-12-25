package com.apphouse.mailbox.domain.model;

/**
 * Datos ligados a un {@code state} OAuth2 de un solo uso en la sesión del actor.
 */
public record OAuthState(Long accountId, Long actorId) {
}
