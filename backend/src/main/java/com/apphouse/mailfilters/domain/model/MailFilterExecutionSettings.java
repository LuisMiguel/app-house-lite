package com.apphouse.mailfilters.domain.model;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ajustes de ejecución de filtros: máximo de intentos y espera exponencial entre reintentos
 * ({@code min(retryBaseDelay * 2^(attempts-1), retryMaxDelay)}). Valores por defecto: 5 intentos,
 * 5 minutos de espera base y 24 horas de espera máxima. Java puro: valida al construir y falla al
 * arrancar nombrando la propiedad y su variable de entorno, nunca el valor recibido.
 */
public record MailFilterExecutionSettings(
        int maxAttempts,
        Duration retryBaseDelay,
        Duration retryMaxDelay) {

    public static final int DEFAULT_MAX_ATTEMPTS = 5;
    public static final Duration DEFAULT_RETRY_BASE_DELAY = Duration.ofMinutes(5);
    public static final Duration DEFAULT_RETRY_MAX_DELAY = Duration.ofHours(24);

    private static final Pattern SHORT_DURATION = Pattern.compile("^(\\d+)(ms|s|m|h|d)$");
    private static final int MAX_DOUBLINGS = 63;

    public MailFilterExecutionSettings {
        if (maxAttempts < 1) {
            throw invalidMaxAttempts();
        }
        if (retryBaseDelay == null || retryBaseDelay.isZero() || retryBaseDelay.isNegative()) {
            throw invalidRetryBaseDelay();
        }
        if (retryMaxDelay == null || retryMaxDelay.isZero() || retryMaxDelay.isNegative()) {
            throw invalidRetryMaxDelay();
        }
        if (retryMaxDelay.compareTo(retryBaseDelay) < 0) {
            throw invalidDelayOrder();
        }
    }

    /**
     * Construye los ajustes a partir de los valores en bruto de la configuración; los valores
     * vacíos usan los valores por defecto.
     */
    public static MailFilterExecutionSettings from(
            String rawMaxAttempts, String rawRetryBaseDelay, String rawRetryMaxDelay) {
        return new MailFilterExecutionSettings(
                parseMaxAttempts(rawMaxAttempts),
                parseRetryBaseDelay(rawRetryBaseDelay),
                parseRetryMaxDelay(rawRetryMaxDelay));
    }

    /**
     * Espera antes del siguiente intento tras el fallo número {@code attempts} (1 para el primer
     * fallo). Protegido frente a desbordamiento: nunca supera {@code retryMaxDelay}.
     */
    public Duration delayForAttempt(int attempts) {
        if (attempts < 1) {
            throw new IllegalArgumentException("Attempt number must be at least 1");
        }
        int doublings = attempts - 1;
        if (doublings >= MAX_DOUBLINGS) {
            return retryMaxDelay;
        }
        Duration delay = retryBaseDelay;
        for (int i = 0; i < doublings; i++) {
            if (delay.compareTo(retryMaxDelay) >= 0) {
                return retryMaxDelay;
            }
            try {
                delay = delay.multipliedBy(2);
            } catch (ArithmeticException ex) {
                return retryMaxDelay;
            }
        }
        return delay.compareTo(retryMaxDelay) > 0 ? retryMaxDelay : delay;
    }

    private static int parseMaxAttempts(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MAX_ATTEMPTS;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) {
                throw invalidMaxAttempts();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw invalidMaxAttempts();
        }
    }

    private static Duration parseRetryBaseDelay(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_RETRY_BASE_DELAY;
        }
        return parsePositiveDuration(raw, invalidRetryBaseDelay());
    }

    private static Duration parseRetryMaxDelay(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_RETRY_MAX_DELAY;
        }
        return parsePositiveDuration(raw, invalidRetryMaxDelay());
    }

    private static Duration parsePositiveDuration(String raw, IllegalStateException invalid) {
        String value = raw.trim();
        try {
            Matcher matcher = SHORT_DURATION.matcher(value);
            Duration duration;
            if (matcher.matches()) {
                long amount = Long.parseLong(matcher.group(1));
                duration = switch (matcher.group(2)) {
                    case "ms" -> Duration.ofMillis(amount);
                    case "s" -> Duration.ofSeconds(amount);
                    case "m" -> Duration.ofMinutes(amount);
                    case "h" -> Duration.ofHours(amount);
                    case "d" -> Duration.ofDays(amount);
                    default -> throw invalid;
                };
            } else {
                duration = Duration.parse(value);
            }
            if (duration.isZero() || duration.isNegative()) {
                throw invalid;
            }
            return duration;
        } catch (RuntimeException ex) {
            throw invalid;
        }
    }

    private static IllegalStateException invalidMaxAttempts() {
        return new IllegalStateException(
                "app.mail-filters.execution.max-attempts "
                        + "(APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS) must be at least 1");
    }

    private static IllegalStateException invalidRetryBaseDelay() {
        return new IllegalStateException(
                "app.mail-filters.execution.retry-base-delay "
                        + "(APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY) "
                        + "must be a positive duration");
    }

    private static IllegalStateException invalidRetryMaxDelay() {
        return new IllegalStateException(
                "app.mail-filters.execution.retry-max-delay "
                        + "(APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY) "
                        + "must be a positive duration");
    }

    private static IllegalStateException invalidDelayOrder() {
        return new IllegalStateException(
                "app.mail-filters.execution.retry-max-delay "
                        + "(APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY) must be greater than or "
                        + "equal to app.mail-filters.execution.retry-base-delay "
                        + "(APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY)");
    }
}
