package com.apphouse.audit.domain.port.in;

import com.apphouse.audit.domain.model.AuditLogPage;
import com.apphouse.audit.domain.model.AuditLogQuery;

/**
 * Caso de uso de consulta paginada de auditoría con alcance del módulo {@code access-logs}.
 */
public interface AuditLogQueryUseCase {

    AuditLogPage listAuditLogs(String actorEmail, AuditLogQuery query, int page, int size);
}
