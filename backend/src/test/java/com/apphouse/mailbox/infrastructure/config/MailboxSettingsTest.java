package com.apphouse.mailbox.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailboxSettingsTest {

    private static final String KEY_B64 = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void parsesAndNormalizesValidValues() {
        MailboxSettings settings = MailboxSettings.from(
                " client-id ", " client-secret ", " https://app.example.com/oauth/callback ",
                " " + KEY_B64 + " ", "10m");

        assertThat(settings.clientId()).isEqualTo("client-id");
        assertThat(settings.clientSecret()).isEqualTo("client-secret");
        assertThat(settings.redirectUri()).isEqualTo("https://app.example.com/oauth/callback");
        assertThat(settings.tokenEncryptionKey()).hasSize(32);
        assertThat(settings.oauthStateTtl()).isEqualTo(Duration.ofMinutes(10));
        assertThat(settings.toString())
                .contains("clientId=***")
                .contains("clientSecret=***")
                .contains("tokenEncryptionKey=***")
                .doesNotContain("client-secret")
                .doesNotContain(KEY_B64);
    }

    @Test
    void encryptionKeyIsDefensivelyCopied() {
        MailboxSettings settings = MailboxSettings.from(
                "client-id", "client-secret", "http://localhost:8080/cb", KEY_B64, "10m");
        byte[] first = settings.tokenEncryptionKey();
        first[0] = 0;
        byte[] second = settings.tokenEncryptionKey();

        assertThat(second).hasSize(32);
        assertThat(second[0]).isNotEqualTo((byte) 0);
    }

    @Test
    void constructorCopiesInputKeyArray() {
        byte[] key = Base64.getDecoder().decode(KEY_B64);
        MailboxSettings settings = new MailboxSettings(
                "id", "secret", "http://localhost/cb", key, Duration.ofMinutes(10));

        key[0] = 0;

        assertThat(settings.tokenEncryptionKey()[0]).isNotEqualTo((byte) 0);
    }

    @Test
    void equalsAndHashCodeCompareEncryptionKeyByContent() {
        String otherKeyB64 = Base64.getEncoder().encodeToString(
                "fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8));
        MailboxSettings base = MailboxSettings.from(
                "id", "secret", "http://localhost/cb", KEY_B64, "10m");
        MailboxSettings same = MailboxSettings.from(
                "id", "secret", "http://localhost/cb", KEY_B64, "10m");
        MailboxSettings differentKey = MailboxSettings.from(
                "id", "secret", "http://localhost/cb", otherKeyB64, "10m");
        MailboxSettings differentClientId = MailboxSettings.from(
                "other", "secret", "http://localhost/cb", KEY_B64, "10m");

        assertThat(base).isEqualTo(same).hasSameHashCodeAs(same);
        assertThat(base).isNotEqualTo(differentKey)
                .isNotEqualTo(differentClientId)
                .isNotEqualTo("other");
    }

    @Test
    void requiresClientIdAndSecret() {
        assertThatThrownBy(() -> MailboxSettings.from(
                null, "secret", "http://localhost/cb", KEY_B64, "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GOOGLE_CLIENT_ID");
        assertThatThrownBy(() -> MailboxSettings.from(
                "  ", "secret", "http://localhost/cb", KEY_B64, "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mailbox.google.client-id");
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", null, "http://localhost/cb", KEY_B64, "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GOOGLE_CLIENT_SECRET");
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", "  ", "http://localhost/cb", KEY_B64, "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.mailbox.google.client-secret");
    }

    @Test
    void validatesRedirectUri() {
        assertThat(MailboxSettings.from(
                "id", "secret", "http://localhost:8080/api/v1/mailbox/oauth/callback",
                KEY_B64, "10m").redirectUri())
                .isEqualTo("http://localhost:8080/api/v1/mailbox/oauth/callback");
        assertThat(MailboxSettings.from(
                "id", "secret", "https://example.com/callback", KEY_B64, "10m").redirectUri())
                .isEqualTo("https://example.com/callback");

        List<String> invalid = List.of(
                "",
                "   ",
                "ftp://example.com/cb",
                "/relative/cb",
                "http://",
                "http://user:pass@example.com/cb",
                "http://example.com/cb?x=1",
                "http://example.com/cb#frag",
                "not a url");
        for (String uri : invalid) {
            assertThatThrownBy(() -> MailboxSettings.from(
                    "id", "secret", uri, KEY_B64, "10m"))
                    .as("URI inválida %s", uri)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_MAILBOX_OAUTH_REDIRECT_URI");
        }
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", "secret", null, KEY_B64, "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_OAUTH_REDIRECT_URI");
    }

    @Test
    void validatesEncryptionKeyWithoutLeakingValue() {
        String fakeSecret = "c2VjcmV0LXNlY3JldA==";
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", "secret", "http://localhost/cb", null, "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_TOKEN_ENCRYPTION_KEY");
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", "secret", "http://localhost/cb", "   ", "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_TOKEN_ENCRYPTION_KEY");
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", "secret", "http://localhost/cb", "not base64!!", "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_TOKEN_ENCRYPTION_KEY")
                .hasMessageNotContaining("not base64!!");
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", "secret", "http://localhost/cb", fakeSecret, "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_TOKEN_ENCRYPTION_KEY")
                .hasMessageNotContaining(fakeSecret);
        assertThatThrownBy(() -> MailboxSettings.from(
                "id", "secret", "http://localhost/cb",
                Base64.getEncoder().encodeToString(new byte[31]), "10m"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32-byte");
    }

    @Test
    void parsesOAuthStateTtlFormats() {
        assertThat(MailboxSettings.from("id", "secret", "http://localhost/cb", KEY_B64, "500ms")
                .oauthStateTtl()).isEqualTo(Duration.ofMillis(500));
        assertThat(MailboxSettings.from("id", "secret", "http://localhost/cb", KEY_B64, "30s")
                .oauthStateTtl()).isEqualTo(Duration.ofSeconds(30));
        assertThat(MailboxSettings.from("id", "secret", "http://localhost/cb", KEY_B64, "15m")
                .oauthStateTtl()).isEqualTo(Duration.ofMinutes(15));
        assertThat(MailboxSettings.from("id", "secret", "http://localhost/cb", KEY_B64, "2h")
                .oauthStateTtl()).isEqualTo(Duration.ofHours(2));
        assertThat(MailboxSettings.from("id", "secret", "http://localhost/cb", KEY_B64, "1d")
                .oauthStateTtl()).isEqualTo(Duration.ofDays(1));
        assertThat(MailboxSettings.from("id", "secret", "http://localhost/cb", KEY_B64, "PT5M")
                .oauthStateTtl()).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void rejectsInvalidOAuthStateTtl() {
        for (String ttl : new String[] {
                null, "", "   ", "0s", "-1m", "abc", "10x", "0"}) {
            assertThatThrownBy(() -> MailboxSettings.from(
                    "id", "secret", "http://localhost/cb", KEY_B64, ttl))
                    .as("TTL inválido %s", ttl)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_MAILBOX_OAUTH_STATE_TTL");
        }
    }

    @Test
    void canonicalConstructorValidatesFields() {
        byte[] key = Base64.getDecoder().decode(KEY_B64);

        assertThatThrownBy(() -> new MailboxSettings(
                "id", "secret", "http://localhost/cb", new byte[31], Duration.ofMinutes(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_TOKEN_ENCRYPTION_KEY");
        assertThatThrownBy(() -> new MailboxSettings(
                "id", "secret", "http://localhost/cb", key, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_OAUTH_STATE_TTL");
        assertThatThrownBy(() -> new MailboxSettings(
                "id", "secret", "http://localhost/cb", key, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_OAUTH_STATE_TTL");
        assertThatThrownBy(() -> new MailboxSettings(
                "id", "secret", "http://localhost/cb", key, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_OAUTH_STATE_TTL");
    }
}
