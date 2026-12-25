package com.apphouse.mailbox.domain.model;

/**
 * Tokens resultantes de un intercambio OAuth2. El {@code toString} nunca muestra los valores.
 */
public record OAuthTokens(String accessToken, String refreshToken, String scope) {

    @Override
    public String toString() {
        return "OAuthTokens[redacted]";
    }
}
