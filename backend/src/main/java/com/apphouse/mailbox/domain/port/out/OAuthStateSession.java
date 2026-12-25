package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.OAuthState;
import java.util.Optional;

/**
 * Almacén del {@code state} OAuth2 de un solo uso ligado a la sesión HTTP del actor y a la cuenta.
 */
public interface OAuthStateSession {

    String createState(Long accountId, Long actorId);

    Optional<OAuthState> consumeState(String state);
}
