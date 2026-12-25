package com.apphouse.audit.domain.port.out;

import com.apphouse.audit.domain.model.AuditEvent;

/**
 * Puerto de salida reutilizable para registrar acciones administrativas auditables. Las historias
 * posteriores lo inyectan en sus casos de uso y emiten su propio {@code action}.
 */
public interface AuditLogRecorder {

    void record(AuditEvent event);
}
