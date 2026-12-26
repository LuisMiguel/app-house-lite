package com.apphouse.mailbox.infrastructure.scheduler;

import com.apphouse.mailbox.domain.port.in.MailAttachmentRetentionUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Tarea programada de retención de adjuntos descargados: ejecuta la purga con el cron configurable
 * ({@code app.mailbox.attachments.retention-cron}, por defecto 03:30 UTC), la protege con el
 * bloqueo distribuido ShedLock ({@code mail-attachment-retention}) y registra el resultado o el
 * fallo sin interrumpir la planificación.
 */
public class MailAttachmentRetentionScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(MailAttachmentRetentionScheduler.class);

    private final MailAttachmentRetentionUseCase retentionUseCase;

    public MailAttachmentRetentionScheduler(
            MailAttachmentRetentionUseCase retentionUseCase) {
        this.retentionUseCase = retentionUseCase;
    }

    @Scheduled(cron = "${app.mailbox.attachments.retention-cron:0 30 3 * * *}", zone = "UTC")
    @SchedulerLock(
            name = "mail-attachment-retention",
            lockAtMostFor = "${app.scheduling.mail-attachment-retention.lock-at-most-for:10m}",
            lockAtLeastFor = "${app.scheduling.mail-attachment-retention.lock-at-least-for:1m}")
    public void purgeExpiredAttachments() {
        try {
            int purged = retentionUseCase.purgeExpired();
            log.info("Mailbox scheduled attachment retention completed: purged={}", purged);
        } catch (RuntimeException ex) {
            log.error(
                    "Mailbox scheduled attachment retention failed: {} - {}",
                    ex.getClass().getName(),
                    ex.getMessage());
        }
    }
}
