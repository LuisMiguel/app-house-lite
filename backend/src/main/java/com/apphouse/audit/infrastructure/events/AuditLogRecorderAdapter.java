package com.apphouse.audit.infrastructure.events;

import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Adaptador tolerante a fallos del puerto reutilizable {@link AuditLogRecorder}: delega en el
 * servicio de registro y captura cualquier error para que una auditoría fallida nunca altere ni
 * revierta la operación administrativa. Registra solo acción, tipo de entidad y causa (CA6).
 */
public class AuditLogRecorderAdapter implements AuditLogRecorder {

    private static final Logger log = LoggerFactory.getLogger(AuditLogRecorderAdapter.class);

    private final AuditLogRecorder delegate;

    public AuditLogRecorderAdapter(AuditLogRecorder delegate) {
        this.delegate = delegate;
    }

    @Override
    public void record(AuditEvent event) {
        String action = event == null ? null : event.action();
        String entityType = event == null ? null : event.entityType();
        try {
            delegate.record(event);
        } catch (RuntimeException ex) {
            log.error(
                    "Failed to record audit event action={} entityType={} cause={} - {}",
                    action,
                    entityType,
                    ex.getClass().getName(),
                    ex.getMessage());
        }
    }
}
