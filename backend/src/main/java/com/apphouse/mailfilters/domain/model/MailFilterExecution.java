package com.apphouse.mailfilters.domain.model;

import java.time.Instant;

/**
 * Estado de la ejecución de un filtro sobre un correo (pareja filtro-correo). Java puro: valida
 * sus invariantes al construir y en las transiciones.
 *
 * <ul>
 *   <li>{@code PENDING}: creada o reiniciada para reintento.</li>
 *   <li>{@code PROCESSED}: éxito con {@code processedAt}.</li>
 *   <li>{@code ERROR}: fallo reintentable con {@code nextAttemptAt}.</li>
 *   <li>{@code FAILED}: agotados los intentos, sin {@code nextAttemptAt}.</li>
 * </ul>
 */
public record MailFilterExecution(
        Long filterId,
        Long messageId,
        MailFilterExecutionStatus status,
        int attempts,
        String lastError,
        Instant lastAttemptAt,
        Instant nextAttemptAt,
        Instant processedAt) {

    public static final int MAX_ERROR_LENGTH = 500;

    public MailFilterExecution {
        if (filterId == null) {
            throw new IllegalArgumentException("Mail filter execution filterId must not be null");
        }
        if (messageId == null) {
            throw new IllegalArgumentException("Mail filter execution messageId must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("Mail filter execution status must not be null");
        }
        if (attempts < 0) {
            throw new IllegalArgumentException(
                    "Mail filter execution attempts must be greater than or equal to 0");
        }
        if (lastError != null) {
            if (lastError.isBlank()) {
                throw new IllegalArgumentException(
                        "Mail filter execution lastError must not be blank");
            }
            if (lastError.length() > MAX_ERROR_LENGTH) {
                throw new IllegalArgumentException(
                        "Mail filter execution lastError must not exceed "
                                + MAX_ERROR_LENGTH + " characters");
            }
        }
        if (status == MailFilterExecutionStatus.PROCESSED && processedAt == null) {
            throw new IllegalArgumentException(
                    "Processed mail filter execution requires processedAt");
        }
        if (status != MailFilterExecutionStatus.PROCESSED && processedAt != null) {
            throw new IllegalArgumentException(
                    "Only processed mail filter execution may set processedAt");
        }
    }

    public static MailFilterExecution pending(Long filterId, Long messageId, Instant now) {
        requireTimestamp(now);
        return new MailFilterExecution(
                filterId, messageId, MailFilterExecutionStatus.PENDING, 0, null, null, now, null);
    }

    public MailFilterExecution pendingForRetry(Instant now) {
        requireTimestamp(now);
        return new MailFilterExecution(
                filterId, messageId, MailFilterExecutionStatus.PENDING, 0, null, null, now, null);
    }

    public MailFilterExecution processed(Instant now, int newAttempts) {
        requireTimestamp(now);
        return new MailFilterExecution(
                filterId, messageId, MailFilterExecutionStatus.PROCESSED, newAttempts, null, now,
                null, now);
    }

    public MailFilterExecution failed(
            Instant now, int newAttempts, String reason, Instant nextAttemptAtOrNull) {
        requireTimestamp(now);
        MailFilterExecutionStatus nextStatus = nextAttemptAtOrNull == null
                ? MailFilterExecutionStatus.FAILED
                : MailFilterExecutionStatus.ERROR;
        return new MailFilterExecution(
                filterId, messageId, nextStatus, newAttempts, reason, now, nextAttemptAtOrNull,
                null);
    }

    private static void requireTimestamp(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("Mail filter execution timestamp must not be null");
        }
    }
}
