package com.apphouse.audit.domain.model;

import java.time.Instant;

/**
 * Filtros de consulta de {@code access_log}. Todos opcionales; {@code from}/{@code to} inclusivos.
 */
public record AccessLogQuery(Long userId, AccessLogType type, Instant from, Instant to) {
}
