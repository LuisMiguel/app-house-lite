package com.apphouse.audit.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.model.AuditLogEntry;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuditPersistenceMappersTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private final AccessLogMapper accessLogMapper = new AccessLogMapper();
    private final AuditLogMapper auditLogMapper = new AuditLogMapper();

    @Test
    void accessLogMapperRoundTripsAllFields() {
        AccessLogEntry entry = new AccessLogEntry(
                3L, 7L, "ada@gmail.com", AccessLogType.LOGOUT, NOW, "203.0.113.1", "UA/1");

        AccessLogJpaEntity entity = accessLogMapper.toEntity(entry);

        assertThat(entity.getId()).isEqualTo(3L);
        assertThat(entity.getUserId()).isEqualTo(7L);
        assertThat(entity.getEmail()).isEqualTo("ada@gmail.com");
        assertThat(entity.getEventType()).isEqualTo(AccessLogType.LOGOUT);
        assertThat(entity.getOccurredAt()).isEqualTo(NOW);
        assertThat(entity.getIp()).isEqualTo("203.0.113.1");
        assertThat(entity.getUserAgent()).isEqualTo("UA/1");
        assertThat(accessLogMapper.toDomain(entity)).isEqualTo(entry);
    }

    @Test
    void auditLogMapperRoundTripsAllFieldsIncludingJsonMaps() {
        AuditEvent event = new AuditEvent(
                4L, AuditActions.USER_ROLE_CHANGED, AuditEntityTypes.USER, 9L, 2L,
                Map.of("moduleCode", "users", "role", "READER"),
                Map.of("moduleCode", "users", "role", "ADMIN"),
                NOW);

        AuditLogJpaEntity entity = auditLogMapper.toEntity(event);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getActorId()).isEqualTo(4L);
        assertThat(entity.getAction()).isEqualTo(AuditActions.USER_ROLE_CHANGED);
        assertThat(entity.getEntityType()).isEqualTo(AuditEntityTypes.USER);
        assertThat(entity.getEntityId()).isEqualTo(9L);
        assertThat(entity.getGroupId()).isEqualTo(2L);
        assertThat(entity.getPreviousValue()).containsEntry("role", "READER");
        assertThat(entity.getNewValue()).containsEntry("role", "ADMIN");
        assertThat(entity.getOccurredAt()).isEqualTo(NOW);

        AuditLogEntry domain = auditLogMapper.toDomain(entity);
        assertThat(domain.actorId()).isEqualTo(4L);
        assertThat(domain.action()).isEqualTo(AuditActions.USER_ROLE_CHANGED);
        assertThat(domain.entityType()).isEqualTo(AuditEntityTypes.USER);
        assertThat(domain.entityId()).isEqualTo(9L);
        assertThat(domain.groupId()).isEqualTo(2L);
        assertThat(domain.previousValue()).containsEntry("role", "READER");
        assertThat(domain.newValue()).containsEntry("role", "ADMIN");
        assertThat(domain.occurredAt()).isEqualTo(NOW);
    }
}
