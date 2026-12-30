package com.apphouse.mailbox.domain.port.out;

import com.apphouse.mailbox.domain.model.OAuthTokens;

/**
 * Puerto de acceso a las APIs OAuth2/OpenID de Google para conectar cuentas de correo.
 */
public interface GoogleOAuthPort {

    String authorizationUrl(String state, String loginHint);

    OAuthTokens exchangeAuthorizationCode(String code);

    OAuthTokens refreshAccessToken(String refreshToken);

    String fetchProfileEmail(String accessToken);

    void revokeToken(String token);
}
