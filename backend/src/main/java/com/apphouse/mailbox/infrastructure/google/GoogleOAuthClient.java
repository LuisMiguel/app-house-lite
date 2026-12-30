package com.apphouse.mailbox.infrastructure.google;

import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.GoogleOAuthException;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.infrastructure.config.MailboxSettings;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Adaptador REST de {@link GoogleOAuthPort} sobre las APIs OAuth2/OpenID de Google. No usa SDK de
 * Google ni registra tokens, códigos de autorización ni {@code client_secret}.
 */
public class GoogleOAuthClient implements GoogleOAuthPort {

    static final String AUTHORIZATION_ENDPOINT =
            "https://accounts.google.com/o/oauth2/v2/auth";
    static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    static final String PROFILE_ENDPOINT =
            "https://gmail.googleapis.com/gmail/v1/users/me/profile";
    static final String REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke";
    static final String GMAIL_READONLY_SCOPE =
            "https://www.googleapis.com/auth/gmail.readonly";

    private static final int HTTP_UNAUTHORIZED = 401;
    private static final int HTTP_FORBIDDEN = 403;
    private static final int HTTP_BAD_REQUEST = 400;

    private final RestClient restClient;
    private final MailboxSettings settings;

    public GoogleOAuthClient(RestClient restClient, MailboxSettings settings) {
        this.restClient = restClient;
        this.settings = settings;
    }

    @Override
    public String authorizationUrl(String state, String loginHint) {
        if (state == null || state.isBlank()) {
            throw new IllegalArgumentException("OAuth state is required");
        }
        if (loginHint == null || loginHint.isBlank()) {
            throw new IllegalArgumentException("OAuth login hint is required");
        }
        return UriComponentsBuilder.fromUriString(AUTHORIZATION_ENDPOINT)
                .queryParam("response_type", "code")
                .queryParam("client_id", "{clientId}")
                .queryParam("redirect_uri", "{redirectUri}")
                .queryParam("scope", "{scope}")
                .queryParam("access_type", "offline")
                .queryParam("prompt", "{prompt}")
                .queryParam("login_hint", "{loginHint}")
                .queryParam("state", "{state}")
                .encode()
                .buildAndExpand(Map.of(
                        "clientId", settings.clientId(),
                        "redirectUri", settings.redirectUri(),
                        "scope", GMAIL_READONLY_SCOPE,
                        "prompt", "select_account consent",
                        "loginHint", loginHint.trim(),
                        "state", state))
                .toUriString();
    }

    @Override
    public OAuthTokens exchangeAuthorizationCode(String code) {
        if (code == null || code.isBlank()) {
            throw new GoogleOAuthException("Authorization code is required");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        form.add("redirect_uri", settings.redirectUri());
        return postToken(form);
    }

    @Override
    public OAuthTokens refreshAccessToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new GoogleOAuthException("Refresh token is required");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        return postToken(form);
    }

    @Override
    public String fetchProfileEmail(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new GoogleAuthRejectedException("Google access token is required");
        }
        try {
            ProfileResponse response = restClient.get()
                    .uri(PROFILE_ENDPOINT)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .onStatus(status -> status.value() == HTTP_UNAUTHORIZED
                                    || status.value() == HTTP_FORBIDDEN,
                            (request, res) -> {
                                throw new GoogleAuthRejectedException(
                                        "Google profile authentication rejected");
                            })
                    .onStatus(HttpStatusCode::isError, (request, res) -> {
                        throw new GoogleOAuthException(
                                "Google profile request failed with status "
                                        + res.getStatusCode().value());
                    })
                    .body(ProfileResponse.class);
            if (response == null || response.emailAddress() == null
                    || response.emailAddress().isBlank()) {
                throw new GoogleOAuthException(
                        "Google profile response did not include an email address");
            }
            return response.emailAddress();
        } catch (GoogleAuthRejectedException | GoogleOAuthException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new GoogleOAuthException("Google profile request failed", ex);
        }
    }

    @Override
    public void revokeToken(String token) {
        if (token == null || token.isBlank()) {
            throw new GoogleOAuthException("Token to revoke is required");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("token", token);
        try {
            restClient.post()
                    .uri(REVOKE_ENDPOINT)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, res) -> {
                        throw new GoogleOAuthException(
                                "Google token revocation failed with status "
                                        + res.getStatusCode().value());
                    })
                    .toBodilessEntity();
        } catch (GoogleOAuthException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new GoogleOAuthException("Google token revocation failed", ex);
        }
    }

    private OAuthTokens postToken(MultiValueMap<String, String> form) {
        try {
            TokenResponse response = restClient.post()
                    .uri(TOKEN_ENDPOINT)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .onStatus(status -> status.value() == HTTP_UNAUTHORIZED
                                    || status.value() == HTTP_FORBIDDEN,
                            (request, res) -> {
                                throw new GoogleAuthRejectedException(
                                        "Google OAuth authentication rejected");
                            })
                    .onStatus(HttpStatusCode::isError, (request, res) -> {
                        if (isInvalidGrant(res)) {
                            throw new GoogleAuthRejectedException(
                                    "Google OAuth authorization rejected");
                        }
                        if (res.getStatusCode().value() == HTTP_BAD_REQUEST) {
                            throw new GoogleOAuthException(
                                    "Google OAuth request failed with status "
                                            + HTTP_BAD_REQUEST);
                        }
                        throw new GoogleOAuthException(
                                "Google OAuth request failed with status "
                                        + res.getStatusCode().value());
                    })
                    .body(TokenResponse.class);
            if (response == null || response.accessToken() == null
                    || response.accessToken().isBlank()) {
                throw new GoogleOAuthException(
                        "Google token response did not include an access token");
            }
            return new OAuthTokens(
                    response.accessToken(), response.refreshToken(), response.scope());
        } catch (GoogleAuthRejectedException | GoogleOAuthException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new GoogleOAuthException("Google OAuth request failed", ex);
        }
    }

    private static boolean isInvalidGrant(ClientHttpResponse response) {
        try {
            if (response.getStatusCode().value() != HTTP_BAD_REQUEST) {
                return false;
            }
            String body = StreamUtils.copyToString(
                    response.getBody(), StandardCharsets.UTF_8);
            return body.contains("invalid_grant");
        } catch (IOException ex) {
            return false;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("scope") String scope) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProfileResponse(@JsonProperty("emailAddress") String emailAddress) {
    }
}
