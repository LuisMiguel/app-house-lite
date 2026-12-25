package com.apphouse.audit.infrastructure.scheduler;

import com.apphouse.audit.domain.model.PurgeResult;
import com.apphouse.audit.domain.port.in.LogRetentionUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Tarea programada de retención: ejecuta la purga con el cron configurable
 * ({@code app.logs.retention-cron}, por defecto diario a las 03:00), la protege con el bloqueo
 * distribuido ShedLock ({@code log-retention}) y registra el resultado o el fallo sin interrumpir
 * la planificación.
 */
public class LogRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(LogRetentionScheduler.class);

    private final LogRetentionUseCase logRetentionUseCase;

    public LogRetentionScheduler(LogRetentionUseCase logRetentionUseCase) {
        this.logRetentionUseCase = logRetentionUseCase;
    }

    @Scheduled(cron = "${app.logs.retention-cron:0 0 3 * * *}")
    @SchedulerLock(
            name = "log-retention",
            lockAtMostFor = "${app.scheduling.log-retention.lock-at-most-for}",
            lockAtLeastFor = "${app.scheduling.log-retention.lock-at-least-for}")
    public void purgeExpiredLogs() {
        try {
            PurgeResult result = logRetentionUseCase.purge();
            log.info(
                    "Log retention purge completed: accessLogsDeleted={} auditLogsDeleted={}",
                    result.accessLogsDeleted(),
                    result.auditLogsDeleted());
        } catch (RuntimeException ex) {
            log.error(
                    "Log retention purge failed: {} - {}",
                    ex.getClass().getName(),
                    ex.getMessage());
        }
    }
}
