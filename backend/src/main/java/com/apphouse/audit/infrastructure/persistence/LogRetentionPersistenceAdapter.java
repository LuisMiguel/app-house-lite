package com.apphouse.audit.infrastructure.persistence;

import com.apphouse.audit.domain.model.PurgeResult;
import com.apphouse.audit.domain.port.out.LogRetentionRepository;
import java.time.Instant;
import org.springframework.transaction.annotation.Transactional;

/**
 * Purga transaccional e idempotente de registros anteriores al corte. Ejecuta dos borrados
 * condicionales en orden fijo ({@code access_log} y después {@code audit_log}); dos ejecuciones
 * concurrentes no fallan y el borrado condicional de PostgreSQL evita duplicados.
 */
public class LogRetentionPersistenceAdapter implements LogRetentionRepository {

    private final AccessLogSpringDataRepository accessLogRepository;
    private final AuditLogSpringDataRepository auditLogRepository;

    public LogRetentionPersistenceAdapter(
            AccessLogSpringDataRepository accessLogRepository,
            AuditLogSpringDataRepository auditLogRepository) {
        this.accessLogRepository = accessLogRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public PurgeResult purgeBefore(Instant cutoff) {
        long accessDeleted = accessLogRepository.deleteOlderThan(cutoff);
        long auditDeleted = auditLogRepository.deleteOlderThan(cutoff);
        return new PurgeResult(accessDeleted, auditDeleted);
    }
}
