package com.apphouse.audit.domain.model;

import java.util.List;

/**
 * Página de eventos de acceso en orden descendente por fecha e id.
 */
public record AccessLogPage(
        List<AccessLogEntry> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
