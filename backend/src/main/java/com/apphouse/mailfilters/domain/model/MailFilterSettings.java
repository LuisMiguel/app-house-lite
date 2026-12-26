package com.apphouse.mailfilters.domain.model;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ajustes de configuración del módulo de filtros de correo: periodicidad mínima y límites de
 * evaluación de expresiones regulares. Los valores por defecto son 5 minutos, 200 caracteres y
 * 100 ms. Java puro: valida al construir y falla al arrancar nombrando la propiedad y su variable
 * de entorno, nunca el valor recibido.
 */
public record MailFilterSettings(
        int minPeriodicityMinutes,
        int regexMaxLength,
        Duration regexTimeout) {

    public static final int DEFAULT_MIN_PERIODICITY_MINUTES = 5;
    public static final int DEFAULT_REGEX_MAX_LENGTH = 200;
    public static final Duration DEFAULT_REGEX_TIMEOUT = Duration.ofMillis(100);

    private static final Pattern SHORT_DURATION = Pattern.compile("^(\\d+)(ms|s|m|h|d)$");

    public MailFilterSettings {
        if (minPeriodicityMinutes < 1) {
            throw invalidPeriodicity();
        }
        if (regexMaxLength < 1) {
            throw invalidRegexMaxLength();
        }
        if (regexTimeout == null || regexTimeout.isZero() || regexTimeout.isNegative()) {
            throw invalidRegexTimeout();
        }
    }

    /**
     * Construye los ajustes a partir de los valores en bruto de la configuración; los valores
     * vacíos usan los valores por defecto.
     */
    public static MailFilterSettings from(
            String rawMinPeriodicityMinutes,
            String rawRegexMaxLength,
            String rawRegexTimeout) {
        return new MailFilterSettings(
                parseMinPeriodicity(rawMinPeriodicityMinutes),
                parseRegexMaxLength(rawRegexMaxLength),
                parseRegexTimeout(rawRegexTimeout));
    }

    private static int parseMinPeriodicity(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MIN_PERIODICITY_MINUTES;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) {
                throw invalidPeriodicity();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw invalidPeriodicity();
        }
    }

    private static int parseRegexMaxLength(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_REGEX_MAX_LENGTH;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) {
                throw invalidRegexMaxLength();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw invalidRegexMaxLength();
        }
    }

    private static Duration parseRegexTimeout(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_REGEX_TIMEOUT;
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
                    default -> throw invalidRegexTimeout();
                };
                return requirePositive(duration);
            }
            return requirePositive(Duration.parse(value));
        } catch (RuntimeException ex) {
            throw invalidRegexTimeout();
        }
    }

    private static Duration requirePositive(Duration duration) {
        if (duration.isZero() || duration.isNegative()) {
            throw invalidRegexTimeout();
        }
        return duration;
    }

    private static IllegalStateException invalidPeriodicity() {
        return new IllegalStateException(
                "app.mail-filters.min-periodicity-minutes "
                        + "(APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES) must be at least 1");
    }

    private static IllegalStateException invalidRegexMaxLength() {
        return new IllegalStateException(
                "app.mail-filters.regex.max-length (APP_MAIL_FILTERS_REGEX_MAX_LENGTH) "
                        + "must be at least 1");
    }

    private static IllegalStateException invalidRegexTimeout() {
        return new IllegalStateException(
                "app.mail-filters.regex.timeout (APP_MAIL_FILTERS_REGEX_TIMEOUT) "
                        + "must be a positive duration");
    }
}
