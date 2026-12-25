package com.apphouse.audit.infrastructure.persistence;

import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.model.AuditLogEntry;

/**
 * Mapeo explícito entre {@code AuditEvent}/{@link AuditLogEntry} y {@link AuditLogJpaEntity}.
 */
public class AuditLogMapper {

    public AuditLogEntry toDomain(AuditLogJpaEntity entity) {
        return new AuditLogEntry(
                entity.getId(),
                entity.getActorId(),
                entity.getAction(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getGroupId(),
                entity.getPreviousValue(),
                entity.getNewValue(),
                entity.getOccurredAt());
    }

    public AuditLogJpaEntity toEntity(AuditEvent event) {
        return new AuditLogJpaEntity(
                null,
                event.actorId(),
                event.action(),
                event.entityType(),
                event.entityId(),
                event.groupId(),
                event.previousValue(),
                event.newValue(),
                event.occurredAt());
    }
}
