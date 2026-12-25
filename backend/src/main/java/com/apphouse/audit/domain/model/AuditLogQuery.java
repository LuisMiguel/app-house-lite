package com.apphouse.audit.domain.model;

import java.time.Instant;

/**
 * Filtros de consulta de {@code audit_log}. Todos opcionales; {@code from}/{@code to} inclusivos.
 */
public record AuditLogQuery(Long actorId, String action, Instant from, Instant to) {
}
