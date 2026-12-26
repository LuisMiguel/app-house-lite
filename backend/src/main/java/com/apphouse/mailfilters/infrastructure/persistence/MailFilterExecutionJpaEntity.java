package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Entidad JPA de {@code mail_filter_execution}. Clave primaria compuesta (filtro, correo). Solo
 * existe en infraestructura.
 */
@Entity
@Table(name = "mail_filter_execution")
@IdClass(MailFilterExecutionId.class)
public class MailFilterExecutionJpaEntity {

    @Id
    @Column(name = "filter_id", nullable = false)
    private Long filterId;

    @Id
    @Column(name = "message_id", nullable = false)
    private Long messageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private MailFilterExecutionStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected MailFilterExecutionJpaEntity() {
        // Requerido por JPA
    }

    public MailFilterExecutionJpaEntity(
            Long filterId,
            Long messageId,
            MailFilterExecutionStatus status,
            int attempts,
            String lastError,
            Instant lastAttemptAt,
            Instant nextAttemptAt,
            Instant processedAt) {
        this.filterId = filterId;
        this.messageId = messageId;
        this.status = status;
        this.attempts = attempts;
        this.lastError = lastError;
        this.lastAttemptAt = lastAttemptAt;
        this.nextAttemptAt = nextAttemptAt;
        this.processedAt = processedAt;
    }

    public Long getFilterId() {
        return filterId;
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
}
