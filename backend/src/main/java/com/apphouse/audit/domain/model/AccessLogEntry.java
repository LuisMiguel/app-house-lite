package com.apphouse.audit.domain.model;

import java.time.Instant;

/**
 * Evento de acceso persistido en {@code access_log}. {@code userId} es nulo cuando el email no
 * corresponde a un usuario registrado o es inválido/ausente.
 */
public record AccessLogEntry(
        Long id,
        Long userId,
        String email,
        AccessLogType type,
        Instant occurredAt,
        String ip,
        String userAgent) {
}
