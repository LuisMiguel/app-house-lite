package com.apphouse.mailfilters.infrastructure.scheduler;

import com.apphouse.mailfilters.domain.port.in.MailAttachmentAutoDownloadUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Tarea programada de descarga de adjuntos de correos que coinciden con filtros activos. El cron es
 * configurable ({@code app.mailbox.attachments.download-cron}, por defecto 05:00 UTC); cada cuenta
 * se protege con su propio bloqueo en el caso de uso y un fallo se registra sin interrumpir la
 * planificación.
 */
public class MailAttachmentDownloadScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(MailAttachmentDownloadScheduler.class);

    private final MailAttachmentAutoDownloadUseCase autoDownloadUseCase;

    public MailAttachmentDownloadScheduler(
            MailAttachmentAutoDownloadUseCase autoDownloadUseCase) {
        this.autoDownloadUseCase = autoDownloadUseCase;
    }

    @Scheduled(cron = "${app.mailbox.attachments.download-cron:0 0 5 * * *}", zone = "UTC")
    public void downloadPendingMatches() {
        try {
            int downloaded = autoDownloadUseCase.downloadPendingMatches();
            log.info("Mailbox scheduled attachment download completed: downloaded={}", downloaded);
        } catch (RuntimeException ex) {
            log.error(
                    "Mailbox scheduled attachment download failed: {} - {}",
                    ex.getClass().getName(),
                    ex.getMessage());
        }
    }
}
