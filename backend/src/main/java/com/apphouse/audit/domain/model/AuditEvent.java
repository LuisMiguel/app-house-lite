package com.apphouse.audit.domain.model;

import java.time.Instant;
import java.util.Map;

/**
 * Evento de auditoría emitido por los casos de uso administrativos. {@code occurredAt} puede ser
 * nulo y lo completa el servicio de registro con su reloj.
 */
public record AuditEvent(
        Long actorId,
        String action,
        String entityType,
        Long entityId,
        Long groupId,
        Map<String, Object> previousValue,
        Map<String, Object> newValue,
        Instant occurredAt) {
}
