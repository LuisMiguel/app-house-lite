package com.apphouse.audit.domain.model;

import java.util.List;

/**
 * Página de registros de auditoría en orden descendente por fecha e id.
 */
public record AuditLogPage(
        List<AuditLogEntry> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
