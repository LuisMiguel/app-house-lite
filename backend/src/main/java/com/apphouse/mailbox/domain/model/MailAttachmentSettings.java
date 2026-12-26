package com.apphouse.mailbox.domain.model;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ajustes de descarga y retención de adjuntos de correo. Java puro: valida al construir y falla al
 * arrancar nombrando la propiedad y su variable de entorno, nunca el valor recibido.
 */
public record MailAttachmentSettings(
        long maxSizeBytes,
        Duration downloadTimeout,
        int retentionDays) {

    public static final long DEFAULT_MAX_SIZE_BYTES = 26_214_400L;
    public static final Duration DEFAULT_DOWNLOAD_TIMEOUT = Duration.ofSeconds(30);
    public static final int DEFAULT_RETENTION_DAYS = 30;

    private static final Pattern SHORT_DURATION = Pattern.compile("^(\\d+)(ms|s|m|h|d)$");

    public MailAttachmentSettings {
        if (maxSizeBytes <= 0) {
            throw invalidMaxSizeBytes();
        }
        if (downloadTimeout == null
                || downloadTimeout.isZero()
                || downloadTimeout.isNegative()) {
            throw invalidDownloadTimeout();
        }
        if (retentionDays <= 0) {
            throw invalidRetentionDays();
        }
    }

    /**
     * Construye los ajustes a partir de los valores en bruto de la configuración; los valores
     * vacíos usan los valores por defecto.
     */
    public static MailAttachmentSettings from(
            String rawMaxSizeBytes,
            String rawDownloadTimeout,
            String rawRetentionDays) {
        return new MailAttachmentSettings(
                parseMaxSizeBytes(rawMaxSizeBytes),
                parseDownloadTimeout(rawDownloadTimeout),
                parseRetentionDays(rawRetentionDays));
    }

    private static long parseMaxSizeBytes(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MAX_SIZE_BYTES;
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw invalidMaxSizeBytes();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw invalidMaxSizeBytes();
        }
    }

    private static Duration parseDownloadTimeout(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_DOWNLOAD_TIMEOUT;
        }
        String value = raw.trim();
        try {
            Matcher matcher = SHORT_DURATION.matcher(value);
            if (matcher.matches()) {
                long amount = Long.parseLong(matcher.group(1));
                Duration duration = switch (matcher.group(2)) {
                    case "ms" -> Duration.ofMillis(amount);
                    case "s" -> Duration.ofSeconds(amount);
                    case "m" -> Duration.ofMinutes(amount);
                    case "h" -> Duration.ofHours(amount);
                    case "d" -> Duration.ofDays(amount);
                    default -> throw invalidDownloadTimeout();
                };
                return requirePositive(duration);
            }
            return requirePositive(Duration.parse(value));
        } catch (RuntimeException ex) {
            throw invalidDownloadTimeout();
        }
    }

    private static int parseRetentionDays(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_RETENTION_DAYS;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value <= 0) {
                throw invalidRetentionDays();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw invalidRetentionDays();
        }
    }

    private static Duration requirePositive(Duration duration) {
        if (duration.isZero() || duration.isNegative()) {
            throw invalidDownloadTimeout();
        }
        return duration;
    }

    private static IllegalStateException invalidMaxSizeBytes() {
        return new IllegalStateException(
                "app.mailbox.attachments.max-size-bytes "
                        + "(APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES) must be greater than 0");
    }

    private static IllegalStateException invalidDownloadTimeout() {
        return new IllegalStateException(
                "app.mailbox.attachments.download-timeout "
                        + "(APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT) must be a positive duration");
    }

    private static IllegalStateException invalidRetentionDays() {
        return new IllegalStateException(
                "app.mailbox.attachments.retention-days "
                        + "(APP_MAILBOX_ATTACHMENTS_RETENTION_DAYS) must be at least 1");
    }
}
