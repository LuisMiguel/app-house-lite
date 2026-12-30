package com.apphouse.mailbox.infrastructure.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.GoogleOAuthException;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.infrastructure.config.MailboxSettings;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.RestClient;

class GoogleOAuthClientTest {

    private static final String KEY_B64 = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";

    private MockRestServiceServer server;
    private GoogleOAuthClient client;

    @BeforeEach
    void setUp() {
        MailboxSettings settings = MailboxSettings.from(
                "client-id", "client-secret",
                "http://localhost:8080/api/v1/mailbox/oauth/callback", KEY_B64, "10m");
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GoogleOAuthClient(builder.build(), settings);
    }

    @Test
    void authorizationUrlContainsOfflineSelectAccountConsentSingleReadonlyScopeAndState() {
        String url = client.authorizationUrl("state-123", "user+tag@example.com");

        URI uri = URI.create(url);
        Map<String, List<String>> params = queryParams(uri.getRawQuery());
        assertThat(uri.getScheme() + "://" + uri.getHost() + uri.getPath())
                .isEqualTo("https://accounts.google.com/o/oauth2/v2/auth");
        assertThat(params.get("response_type")).containsExactly("code");
        assertThat(params.get("client_id")).containsExactly("client-id");
        assertThat(params.get("redirect_uri")).containsExactly(
                "http://localhost:8080/api/v1/mailbox/oauth/callback");
        assertThat(params.get("scope")).containsExactly(GMAIL_READONLY);
        assertThat(params).containsOnlyKeys(
                "response_type", "client_id", "redirect_uri", "scope", "access_type", "prompt",
                "login_hint", "state");
        assertThat(params.get("access_type")).containsExactly("offline");
        assertThat(params.get("prompt")).containsExactly("select_account consent");
        assertThat(params.get("login_hint")).containsExactly("user+tag@example.com");
        assertThat(params.get("state")).containsExactly("state-123");
        assertThat(uri.getRawQuery())
                .contains("prompt=select_account%20consent")
                .contains("login_hint=user%2Btag%40example.com");
    }

    @Test
    void authorizationUrlRequiresStateAndLoginHint() {
        assertThatThrownBy(() -> client.authorizationUrl(null, "user@example.com"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.authorizationUrl("  ", "user@example.com"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.authorizationUrl("state-123", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.authorizationUrl("state-123", "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exchangeAuthorizationCodePostsFormAndParsesTokens() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.CONTENT_TYPE,
                        containsString("application/x-www-form-urlencoded")))
                .andExpect(content().string(allOf(
                        containsString("grant_type=authorization_code"),
                        containsString("code=code-1"),
                        containsString("client_id=client-id"),
                        containsString("client_secret=client-secret"),
                        containsString("redirect_uri=http%3A%2F%2Flocalhost%3A8080%2F"
                                + "api%2Fv1%2Fmailbox%2Foauth%2Fcallback"))))
                .andRespond(withSuccess(
                        "{\"access_token\":\"access-1\",\"refresh_token\":\"refresh-1\","
                                + "\"scope\":\"" + GMAIL_READONLY + "\"}",
                        MediaType.APPLICATION_JSON));

        OAuthTokens tokens = client.exchangeAuthorizationCode("code-1");

        assertThat(tokens.accessToken()).isEqualTo("access-1");
        assertThat(tokens.refreshToken()).isEqualTo("refresh-1");
        assertThat(tokens.scope()).isEqualTo(GMAIL_READONLY);
        server.verify();
    }

    @Test
    void exchangeAuthorizationCodeMapsInvalidGrantAnd401Or403ToRejected() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_grant\"}"));

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-secret"))
                .isInstanceOf(GoogleAuthRejectedException.class)
                .hasMessageNotContaining("code-secret")
                .hasMessageNotContaining("client-secret");
        server.verify();

        setUp();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-secret"))
                .isInstanceOf(GoogleAuthRejectedException.class);
        server.verify();

        setUp();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-secret"))
                .isInstanceOf(GoogleAuthRejectedException.class);
        server.verify();
    }

    @Test
    void exchangeAuthorizationCodeMapsOtherFailuresToOAuthException() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_request\"}"));
        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-1"))
                .isInstanceOf(GoogleOAuthException.class)
                .hasMessageContaining("400");
        server.verify();

        setUp();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-1"))
                .isInstanceOf(GoogleOAuthException.class)
                .hasMessageContaining("429");
        server.verify();

        setUp();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(MockRestResponseCreators.withStatus(
                        HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-1"))
                .isInstanceOf(GoogleOAuthException.class)
                .hasMessageContaining("500");
        server.verify();
    }

    @Test
    void exchangeAuthorizationCodeRejectsEmptyOrMalformedResponsesAndBlankCode() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess("{\"refresh_token\":\"refresh-1\"}",
                        MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-1"))
                .isInstanceOf(GoogleOAuthException.class)
                .hasMessageNotContaining("refresh-1");

        setUp();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.exchangeAuthorizationCode("code-1"))
                .isInstanceOf(GoogleOAuthException.class);

        setUp();
        assertThatThrownBy(() -> client.exchangeAuthorizationCode(" "))
                .isInstanceOf(GoogleOAuthException.class);
        assertThatThrownBy(() -> client.exchangeAuthorizationCode(null))
                .isInstanceOf(GoogleOAuthException.class);
    }

    @Test
    void refreshAccessTokenPostsRefreshGrantAndParsesResponse() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(allOf(
                        containsString("grant_type=refresh_token"),
                        containsString("refresh_token=refresh-1"),
                        containsString("client_id=client-id"),
                        containsString("client_secret=client-secret"))))
                .andRespond(withSuccess("{\"access_token\":\"access-new\"}",
                        MediaType.APPLICATION_JSON));

        OAuthTokens tokens = client.refreshAccessToken("refresh-1");

        assertThat(tokens.accessToken()).isEqualTo("access-new");
        assertThat(tokens.refreshToken()).isNull();
        assertThat(tokens.scope()).isNull();
        server.verify();

        setUp();
        assertThatThrownBy(() -> client.refreshAccessToken(" "))
                .isInstanceOf(GoogleOAuthException.class);
        assertThatThrownBy(() -> client.refreshAccessToken(null))
                .isInstanceOf(GoogleOAuthException.class);
    }

    @Test
    void fetchProfileEmailUsesBearerTokenAndMapsErrors() {
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-1"))
                .andRespond(withSuccess("{\"emailAddress\":\"user@gmail.com\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.fetchProfileEmail("access-1")).isEqualTo("user@gmail.com");
        server.verify();

        setUp();
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> client.fetchProfileEmail("access-1"))
                .isInstanceOf(GoogleAuthRejectedException.class);

        setUp();
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> client.fetchProfileEmail("access-1"))
                .isInstanceOf(GoogleAuthRejectedException.class);

        setUp();
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .andRespond(MockRestResponseCreators.withStatus(
                        HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> client.fetchProfileEmail("access-1"))
                .isInstanceOf(GoogleOAuthException.class)
                .hasMessageContaining("500");

        setUp();
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .andRespond(withSuccess("{\"emailAddress\":\"  \"}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.fetchProfileEmail("access-1"))
                .isInstanceOf(GoogleOAuthException.class);

        setUp();
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.fetchProfileEmail("access-1"))
                .isInstanceOf(GoogleOAuthException.class);

        setUp();
        assertThatThrownBy(() -> client.fetchProfileEmail(" "))
                .isInstanceOf(GoogleAuthRejectedException.class);
    }

    @Test
    void revokeTokenPostsTokenInFormNotUrlAndMapsErrors() {
        server.expect(requestTo("https://oauth2.googleapis.com/revoke"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.CONTENT_TYPE,
                        containsString("application/x-www-form-urlencoded")))
                .andExpect(content().string(containsString("token=refresh-1")))
                .andRespond(withSuccess());

        assertThatCode(() -> client.revokeToken("refresh-1")).doesNotThrowAnyException();
        server.verify();

        setUp();
        server.expect(requestTo("https://oauth2.googleapis.com/revoke"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> client.revokeToken("refresh-1"))
                .isInstanceOf(GoogleOAuthException.class)
                .hasMessageContaining("400")
                .hasMessageNotContaining("refresh-1");

        setUp();
        assertThatThrownBy(() -> client.revokeToken(" "))
                .isInstanceOf(GoogleOAuthException.class);
        assertThatThrownBy(() -> client.revokeToken(null))
                .isInstanceOf(GoogleOAuthException.class);
    }

    private static Map<String, List<String>> queryParams(String rawQuery) {
        Map<String, List<String>> params = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = parts.length > 1
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                    : "";
            params.computeIfAbsent(key, ignored -> new java.util.ArrayList<>()).add(value);
        }
        return params;
    }
}
