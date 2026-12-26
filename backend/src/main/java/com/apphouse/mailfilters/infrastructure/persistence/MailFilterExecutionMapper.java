package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterExecution;

/**
 * Mapeo explícito entre {@link MailFilterExecution} de dominio y
 * {@link MailFilterExecutionJpaEntity}.
 */
public class MailFilterExecutionMapper {

    public MailFilterExecution toDomain(MailFilterExecutionJpaEntity entity) {
        return new MailFilterExecution(
                entity.getFilterId(),
                entity.getMessageId(),
                entity.getStatus(),
                entity.getAttempts(),
                entity.getLastError(),
                entity.getLastAttemptAt(),
                entity.getNextAttemptAt(),
                entity.getProcessedAt());
    }

    public MailFilterExecutionJpaEntity toEntity(MailFilterExecution execution) {
        return new MailFilterExecutionJpaEntity(
                execution.filterId(),
                execution.messageId(),
                execution.status(),
                execution.attempts(),
                execution.lastError(),
                execution.lastAttemptAt(),
                execution.nextAttemptAt(),
                execution.processedAt());
    }
}
