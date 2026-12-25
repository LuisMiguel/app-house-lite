package com.apphouse.audit.api.mapper;

import com.apphouse.audit.api.dto.AuditLogPageResponse;
import com.apphouse.audit.api.dto.AuditLogResponse;
import com.apphouse.audit.domain.model.AuditLogEntry;
import com.apphouse.audit.domain.model.AuditLogPage;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Mapeo de registros de auditoría de dominio a DTOs de la API.
 */
@Component
public class AuditLogResponseMapper {

    public AuditLogResponse toResponse(AuditLogEntry entry) {
        return new AuditLogResponse(
                entry.id(),
                entry.actorId(),
                entry.action(),
                entry.entityType(),
                entry.entityId(),
                entry.groupId(),
                entry.previousValue(),
                entry.newValue(),
                entry.occurredAt());
    }

    public AuditLogPageResponse toPageResponse(AuditLogPage page) {
        List<AuditLogResponse> content = page.content().stream()
                .map(this::toResponse)
                .toList();
        return new AuditLogPageResponse(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }
}
