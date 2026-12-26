package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilterRun;

/**
 * Mapeo explícito entre {@link MailFilterRun} de dominio y {@link MailFilterRunJpaEntity}.
 */
public class MailFilterRunMapper {

    public MailFilterRun toDomain(MailFilterRunJpaEntity entity) {
        return new MailFilterRun(
                entity.getId(),
                entity.getFilterId(),
                entity.getStartedAt(),
                entity.getFinishedAt(),
                entity.getTrigger(),
                entity.getActorId(),
                entity.getProcessedCount(),
                entity.getErrorCount(),
                entity.getResult());
    }

    public MailFilterRunJpaEntity toEntity(MailFilterRun run) {
        return new MailFilterRunJpaEntity(
                run.id(),
                run.filterId(),
                run.startedAt(),
                run.finishedAt(),
                run.trigger(),
                run.actorId(),
                run.processedCount(),
                run.errorCount(),
                run.result());
    }
}
