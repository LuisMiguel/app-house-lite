package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import java.time.Instant;

/**
 * Fila de proyección de una ejecución de filtro unida a su correo para la página de ejecuciones.
 */
public final class MailFilterExecutionViewRow {

    private final Long messageId;
    private final MailFilterExecutionStatus status;
    private final int attempts;
    private final String lastError;
    private final Instant lastAttemptAt;
    private final Instant nextAttemptAt;
    private final Instant processedAt;
    private final String subject;
    private final String sender;
    private final Instant receivedAt;

    public MailFilterExecutionViewRow(
            Long messageId,
            MailFilterExecutionStatus status,
            int attempts,
            String lastError,
            Instant lastAttemptAt,
            Instant nextAttemptAt,
            Instant processedAt,
            String subject,
            String sender,
            Instant receivedAt) {
        this.messageId = messageId;
        this.status = status;
        this.attempts = attempts;
        this.lastError = lastError;
        this.lastAttemptAt = lastAttemptAt;
        this.nextAttemptAt = nextAttemptAt;
        this.processedAt = processedAt;
        this.subject = subject;
        this.sender = sender;
        this.receivedAt = receivedAt;
    }

    public Long getMessageId() {
        return messageId;
    }

    public MailFilterExecutionStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getLastAttemptAt() {
        return lastAttemptAt;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public String getSubject() {
        return subject;
    }

    public String getSender() {
        return sender;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
