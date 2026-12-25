package com.apphouse.audit.domain.port.in;

import com.apphouse.audit.domain.model.AccessLogPage;
import com.apphouse.audit.domain.model.AccessLogQuery;

/**
 * Caso de uso de consulta paginada de eventos de acceso con alcance del módulo {@code access-logs}.
 */
public interface AccessLogQueryUseCase {

    AccessLogPage listAccessLogs(String actorEmail, AccessLogQuery query, int page, int size);
}
