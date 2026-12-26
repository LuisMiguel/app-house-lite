package com.apphouse.mailfilters.infrastructure.scheduler;

import com.apphouse.mailfilters.domain.port.in.MailFilterScheduledExecutionUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Tarea programada que sondea los filtros activos y lanza sus runs vencidos. El cron es
 * configurable ({@code app.mail-filters.execution.poll-cron}, por defecto cada minuto UTC); la
 * exclusión entre instancias la garantizan el bloqueo ShedLock por filtro y el índice único parcial
 * de run en curso, por lo que no se usa un bloqueo global de sondeo.
 */
public class MailFilterExecutionScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(MailFilterExecutionScheduler.class);

    private final MailFilterScheduledExecutionUseCase scheduledExecutionUseCase;

    public MailFilterExecutionScheduler(
            MailFilterScheduledExecutionUseCase scheduledExecutionUseCase) {
        this.scheduledExecutionUseCase = scheduledExecutionUseCase;
    }

    @Scheduled(cron = "${app.mail-filters.execution.poll-cron:0 * * * * *}", zone = "UTC")
    public void runDueFilters() {
        try {
            int launched = scheduledExecutionUseCase.runDueFilters();
            log.info("Mail filter scheduled execution completed: launched={}", launched);
        } catch (RuntimeException ex) {
            log.error(
                    "Mail filter scheduled execution failed: {}",
                    ex.getClass().getSimpleName());
        }
    }
}
