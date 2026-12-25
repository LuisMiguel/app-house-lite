package com.apphouse.audit.domain.model;

import java.time.Instant;
import java.util.Map;

/**
 * Registro persistido de auditoría en {@code audit_log}.
 */
public record AuditLogEntry(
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
