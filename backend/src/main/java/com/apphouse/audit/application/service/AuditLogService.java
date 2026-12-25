package com.apphouse.audit.application.service;

import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.audit.domain.port.out.AuditLogRepository;
import java.time.Clock;
import java.util.Objects;

/**
 * Implementación del puerto {@link AuditLogRecorder}: completa la fecha con el reloj si el evento
 * no la trae y delega en el repositorio. Java puro.
 */
public class AuditLogService implements AuditLogRecorder {

    private final AuditLogRepository auditLogRepository;
    private final Clock clock;

    public AuditLogService(AuditLogRepository auditLogRepository, Clock clock) {
        this.auditLogRepository = Objects.requireNonNull(
                auditLogRepository, "auditLogRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public void record(AuditEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Audit event is required");
        }
        AuditEvent toSave = event.occurredAt() != null
                ? event
                : new AuditEvent(
                        event.actorId(),
                        event.action(),
                        event.entityType(),
                        event.entityId(),
                        event.groupId(),
                        event.previousValue(),
                        event.newValue(),
                        clock.instant());
        auditLogRepository.save(toSave);
    }
}
