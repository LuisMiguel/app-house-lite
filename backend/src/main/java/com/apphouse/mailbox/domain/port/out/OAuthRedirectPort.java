package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.OAuthResult;

/**
 * Construye la redirección fija al frontend con el resultado del callback OAuth2.
 */
public interface OAuthRedirectPort {

    String redirect(OAuthResult result, Long accountId);
}
