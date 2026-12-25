package com.apphouse.mailbox.infrastructure.scheduler;

import com.apphouse.mailbox.domain.port.in.MailSyncUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Tarea programada diaria de sincronización de cuentas Gmail {@code CONNECTED}. El cron es
 * configurable ({@code app.mailbox.sync.cron}, por defecto 04:00 UTC); cada cuenta se protege con
 * su propio bloqueo en el caso de uso y un fallo se registra sin interrumpir la planificación.
 */
public class MailSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(MailSyncScheduler.class);

    private final MailSyncUseCase mailSyncUseCase;

    public MailSyncScheduler(MailSyncUseCase mailSyncUseCase) {
        this.mailSyncUseCase = mailSyncUseCase;
    }

    @Scheduled(cron = "${app.mailbox.sync.cron:0 0 4 * * *}", zone = "UTC")
    public void syncConnectedAccounts() {
        try {
            int processed = mailSyncUseCase.syncConnectedAccounts();
            log.info("Mailbox scheduled sync completed: accountsProcessed={}", processed);
        } catch (RuntimeException ex) {
            log.error(
                    "Mailbox scheduled sync failed: {} - {}",
                    ex.getClass().getName(),
                    ex.getMessage());
        }
    }
}
