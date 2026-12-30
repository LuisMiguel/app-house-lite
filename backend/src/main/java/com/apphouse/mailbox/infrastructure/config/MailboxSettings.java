package com.apphouse.mailbox.infrastructure.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Propiedades de configuración del módulo {@code mailbox} ya normalizadas y validadas. Falla al
 * arrancar con un mensaje que nombra la variable sin mostrar nunca su valor. El {@code toString}
 * redacta las credenciales.
 */
public record MailboxSettings(
        String clientId,
        String clientSecret,
        String redirectUri,
        byte[] tokenEncryptionKey,
        Duration oauthStateTtl,
        Instant syncStartDate) {

    private static final Pattern SHORT_DURATION =
            Pattern.compile("^(\\d+)(ms|s|m|h|d)$");

    public MailboxSettings {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException(
                    "app.mailbox.google.client-id (GOOGLE_CLIENT_ID) is required");
        }
        if (clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalStateException(
                    "app.mailbox.google.client-secret (GOOGLE_CLIENT_SECRET) is required");
        }
        redirectUri = normalizeRedirectUri(redirectUri);
        if (tokenEncryptionKey == null || tokenEncryptionKey.length != 32) {
            throw new IllegalStateException(
                    "app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) "
                            + "must be a Base64-encoded 32-byte key");
        }
        if (oauthStateTtl == null || oauthStateTtl.isZero() || oauthStateTtl.isNegative()) {
            throw invalidStateTtl();
        }
        tokenEncryptionKey = tokenEncryptionKey.clone();
    }

    public MailboxSettings(
            String clientId,
            String clientSecret,
            String redirectUri,
            byte[] tokenEncryptionKey,
            Duration oauthStateTtl) {
        this(clientId, clientSecret, redirectUri, tokenEncryptionKey, oauthStateTtl, null);
    }

    /**
     * Construye y valida los ajustes a partir de los valores en bruto de la configuración, sin
     * fecha de inicio de primera carga.
     */
    public static MailboxSettings from(
            String rawClientId,
            String rawClientSecret,
            String rawRedirectUri,
            String rawTokenEncryptionKeyBase64,
            String rawOAuthStateTtl) {
        return from(
                rawClientId, rawClientSecret, rawRedirectUri, rawTokenEncryptionKeyBase64,
                rawOAuthStateTtl, null);
    }

    /**
     * Construye y valida los ajustes a partir de los valores en bruto de la configuración.
     */
    public static MailboxSettings from(
            String rawClientId,
            String rawClientSecret,
            String rawRedirectUri,
            String rawTokenEncryptionKeyBase64,
            String rawOAuthStateTtl,
            String rawSyncStartDate) {
        return new MailboxSettings(
                rawClientId == null ? null : rawClientId.trim(),
                rawClientSecret == null ? null : rawClientSecret.trim(),
                rawRedirectUri,
                decodeEncryptionKey(rawTokenEncryptionKeyBase64),
                parseDuration(rawOAuthStateTtl),
                parseSyncStartDate(rawSyncStartDate));
    }

    @Override
    public byte[] tokenEncryptionKey() {
        return tokenEncryptionKey == null ? null : tokenEncryptionKey.clone();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MailboxSettings that)) {
            return false;
        }
        return Objects.equals(clientId, that.clientId)
                && Objects.equals(clientSecret, that.clientSecret)
                && Objects.equals(redirectUri, that.redirectUri)
                && Arrays.equals(tokenEncryptionKey, that.tokenEncryptionKey)
                && Objects.equals(oauthStateTtl, that.oauthStateTtl)
                && Objects.equals(syncStartDate, that.syncStartDate);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(
                clientId, clientSecret, redirectUri, oauthStateTtl, syncStartDate);
        return 31 * result + Arrays.hashCode(tokenEncryptionKey);
    }

    @Override
    public String toString() {
        return "MailboxSettings[clientId=***, clientSecret=***, redirectUri=" + redirectUri
                + ", tokenEncryptionKey=***, oauthStateTtl=" + oauthStateTtl
                + ", syncStartDate=" + syncStartDate + "]";
    }

    private static byte[] decodeEncryptionKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalStateException(
                    "app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) "
                            + "is required");
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(rawKey.trim());
        } catch (IllegalArgumentException ex) {
            throw invalidEncryptionKey();
        }
        if (decoded.length != 32) {
            throw invalidEncryptionKey();
        }
        return decoded;
    }

    private static IllegalStateException invalidEncryptionKey() {
        return new IllegalStateException(
                "app.mailbox.token-encryption-key (APP_MAILBOX_TOKEN_ENCRYPTION_KEY) "
                        + "must be a Base64-encoded 32-byte key");
    }

    private static Duration parseDuration(String rawDuration) {
        if (rawDuration == null || rawDuration.isBlank()) {
            throw invalidStateTtl();
        }
        String trimmed = rawDuration.trim();
        try {
            Matcher matcher = SHORT_DURATION.matcher(trimmed);
            if (matcher.matches()) {
                long amount = Long.parseLong(matcher.group(1));
                Duration duration = switch (matcher.group(2)) {
                    case "ms" -> Duration.ofMillis(amount);
                    case "s" -> Duration.ofSeconds(amount);
                    case "m" -> Duration.ofMinutes(amount);
                    case "h" -> Duration.ofHours(amount);
                    case "d" -> Duration.ofDays(amount);
                    default -> throw invalidStateTtl();
                };
                return requirePositive(duration);
            }
            return requirePositive(Duration.parse(trimmed));
        } catch (RuntimeException ex) {
            throw invalidStateTtl();
        }
    }

    private static Duration requirePositive(Duration duration) {
        if (duration.isZero() || duration.isNegative()) {
            throw invalidStateTtl();
        }
        return duration;
    }

    private static IllegalStateException invalidStateTtl() {
        return new IllegalStateException(
                "app.mailbox.oauth.state-ttl (APP_MAILBOX_OAUTH_STATE_TTL) "
                        + "must be a positive duration");
    }

    private static Instant parseSyncStartDate(String rawStartDate) {
        if (rawStartDate == null || rawStartDate.isBlank()) {
            return null;
        }
        String trimmed = rawStartDate.trim();
        try {
            return LocalDate.parse(trimmed).atStartOfDay(ZoneOffset.UTC).toInstant();
        } catch (DateTimeParseException ignored) {
            // Intenta ISO-8601 instantáneo.
        }
        try {
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            throw new IllegalStateException(
                    "app.mailbox.sync.start-date (APP_MAILBOX_SYNC_START_DATE) must be a date "
                            + "yyyy-MM-dd or an ISO-8601 instant");
        }
    }

    private static String normalizeRedirectUri(String rawRedirectUri) {
        if (rawRedirectUri == null || rawRedirectUri.isBlank()) {
            throw new IllegalStateException(
                    "app.mailbox.google.redirect-uri (APP_MAILBOX_OAUTH_REDIRECT_URI) is required");
        }
        String trimmed = rawRedirectUri.trim();
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException ex) {
            throw invalidRedirectUri();
        }
        String scheme = uri.getScheme();
        if (scheme == null
                || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                || uri.isOpaque()
                || uri.getHost() == null
                || uri.getHost().isBlank()
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw invalidRedirectUri();
        }
        return trimmed;
    }

    private static IllegalStateException invalidRedirectUri() {
        return new IllegalStateException(
                "app.mailbox.google.redirect-uri (APP_MAILBOX_OAUTH_REDIRECT_URI) must be an "
                        + "absolute http/https URL with host, without credentials, query or fragment");
    }
}
