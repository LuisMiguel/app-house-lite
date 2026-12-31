package com.apphouse.mailfilters.infrastructure.persistence;

import com.apphouse.mailfilters.domain.model.MailFilter;

/**
 * Mapeo explícito entre {@link MailFilter} de dominio y {@link MailFilterJpaEntity}.
 */
public class MailFilterMapper {

    private final MailFilterCriteriaJsonMapper criteriaJsonMapper;

    public MailFilterMapper(MailFilterCriteriaJsonMapper criteriaJsonMapper) {
        this.criteriaJsonMapper = criteriaJsonMapper;
    }

    public MailFilter toDomain(MailFilterJpaEntity entity) {
        return new MailFilter(
                entity.getId(),
                entity.getAccountId(),
                entity.getName(),
                entity.getDescription(),
                criteriaJsonMapper.toCriteria(entity.getCriteria()),
                entity.getProcessorCode(),
                entity.getProcessorPasswordEncrypted(),
                entity.getPeriodicityMinutes(),
                entity.isActive(),
                entity.isDeleted(),
                entity.getCreatedAt(),
                entity.getVersion());
    }

    public MailFilterJpaEntity toEntity(MailFilter filter) {
        return new MailFilterJpaEntity(
                filter.id(),
                filter.accountId(),
                filter.name(),
                filter.description(),
                criteriaJsonMapper.toMap(filter.criteria()),
                filter.processorCode(),
                filter.processorPasswordEncrypted(),
                filter.periodicityMinutes(),
                filter.active(),
                filter.deleted(),
                filter.createdAt(),
                filter.version());
    }
}
