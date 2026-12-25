package com.apphouse.audit.api.dto;

import java.time.Instant;
import java.util.Map;

/**
 * DTO de registro de auditoría expuesto por la API.
 */
public record AuditLogResponse(
        Long id,
        Long actorId,
        String action,
        String entityType,
        Long entityId,
        Long groupId,
        Map<String, Object> previousValue,
        Map<String, Object> newValue,
        Instant occurredAt) {
}
