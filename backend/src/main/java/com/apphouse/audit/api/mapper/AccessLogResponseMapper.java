package com.apphouse.audit.api.mapper;

import com.apphouse.audit.api.dto.AccessLogPageResponse;
import com.apphouse.audit.api.dto.AccessLogResponse;
import com.apphouse.audit.domain.model.AccessLogEntry;
import com.apphouse.audit.domain.model.AccessLogPage;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Mapeo de eventos de acceso de dominio a DTOs de la API.
 */
@Component
public class AccessLogResponseMapper {

    public AccessLogResponse toResponse(AccessLogEntry entry) {
        return new AccessLogResponse(
                entry.id(),
                entry.userId(),
                entry.email(),
                entry.type() == null ? null : entry.type().name(),
                entry.occurredAt(),
                entry.ip(),
                entry.userAgent());
    }

    public AccessLogPageResponse toPageResponse(AccessLogPage page) {
        List<AccessLogResponse> content = page.content().stream()
                .map(this::toResponse)
                .toList();
        return new AccessLogPageResponse(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }
}
