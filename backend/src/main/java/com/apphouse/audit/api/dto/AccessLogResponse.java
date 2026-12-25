package com.apphouse.audit.api.dto;

import java.time.Instant;

/**
 * DTO de evento de acceso expuesto por la API.
 */
public record AccessLogResponse(
        Long id,
        Long userId,
        String email,
        String type,
        Instant occurredAt,
        String ip,
        String userAgent) {
}
