package com.apphouse.audit.api.dto;

import java.util.List;

/**
 * DTO de página de registros de auditoría.
 */
public record AuditLogPageResponse(
        List<AuditLogResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
