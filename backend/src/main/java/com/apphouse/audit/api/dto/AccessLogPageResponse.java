package com.apphouse.audit.api.dto;

import java.util.List;

/**
 * DTO de página de eventos de acceso.
 */
public record AccessLogPageResponse(
        List<AccessLogResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
