package com.apphouse.audit.infrastructure.persistence;

import com.apphouse.audit.domain.model.AccessLogEntry;

/**
 * Mapeo explícito entre {@link AccessLogEntry} y {@link AccessLogJpaEntity}.
 */
public class AccessLogMapper {

    public AccessLogEntry toDomain(AccessLogJpaEntity entity) {
        return new AccessLogEntry(
                entity.getId(),
                entity.getUserId(),
                entity.getEmail(),
                entity.getEventType(),
                entity.getOccurredAt(),
                entity.getIp(),
                entity.getUserAgent());
    }

    public AccessLogJpaEntity toEntity(AccessLogEntry entry) {
        return new AccessLogJpaEntity(
                entry.id(),
                entry.userId(),
                entry.email(),
                entry.type(),
                entry.occurredAt(),
                entry.ip(),
                entry.userAgent());
    }
}
