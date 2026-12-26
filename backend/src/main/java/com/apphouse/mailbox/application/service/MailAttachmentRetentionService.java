package com.apphouse.mailbox.application.service;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentSettings;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.port.in.MailAttachmentRetentionUseCase;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Retención de adjuntos descargados: purga los ficheros cuyo {@code downloadedAt} supera los días
 * configurados y deja el adjunto en {@code PURGED} conservando sus metadatos. Java puro: usa locks
 * por adjunto para no competir con descargas y nunca registra contenido ni rutas.
 */
public class MailAttachmentRetentionService implements MailAttachmentRetentionUseCase {

    private static final Logger log =
            LoggerFactory.getLogger(MailAttachmentRetentionService.class);
    static final int BATCH_SIZE = 100;

    private final MailAttachmentRepository attachmentRepository;
    private final MailAttachmentStoragePort storage;
    private final MailAttachmentLockPort lockPort;
    private final MailAttachmentSettings settings;
    private final Clock clock;

    public MailAttachmentRetentionService(
            MailAttachmentRepository attachmentRepository,
            MailAttachmentStoragePort storage,
            MailAttachmentLockPort lockPort,
            MailAttachmentSettings settings,
            Clock clock) {
        if (attachmentRepository == null) {
            throw new IllegalArgumentException("MailAttachmentRepository is required");
        }
        if (storage == null) {
            throw new IllegalArgumentException("MailAttachmentStoragePort is required");
        }
        if (lockPort == null) {
            throw new IllegalArgumentException("MailAttachmentLockPort is required");
        }
        if (settings == null) {
            throw new IllegalArgumentException("MailAttachmentSettings is required");
        }
        if (clock == null) {
            throw new IllegalArgumentException("Clock is required");
        }
        this.attachmentRepository = attachmentRepository;
        this.storage = storage;
        this.lockPort = lockPort;
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    public int purgeExpired() {
        Instant cutoff = clock.instant().minus(Duration.ofDays(settings.retentionDays()));
        int purged = 0;
        Set<Long> attempted = new HashSet<>();
        while (true) {
            List<MailAttachmentRecord> batch =
                    attachmentRepository.findPurgeable(cutoff, BATCH_SIZE);
            if (batch == null || batch.isEmpty()) {
                break;
            }
            boolean hasFresh = false;
            for (MailAttachmentRecord attachment : batch) {
                if (attachment == null || attachment.id() == null) {
                    continue;
                }
                if (attempted.add(attachment.id())) {
                    hasFresh = true;
                    if (purgeOne(attachment, cutoff)) {
                        purged++;
                    }
                }
            }
            if (!hasFresh || batch.size() < BATCH_SIZE) {
                break;
            }
        }
        if (purged > 0) {
            log.info("Mail attachment retention purged attachments={}", purged);
        }
        return purged;
    }

    private boolean purgeOne(MailAttachmentRecord candidate, Instant cutoff) {
        Optional<MailAttachmentLock> acquired = lockPort.tryLockAttachment(candidate.id());
        if (acquired.isEmpty()) {
            log.info(
                    "Mail attachment retention skipped attachmentId={} reason=lock-held",
                    candidate.id());
            return false;
        }
        MailAttachmentLock lock = acquired.get();
        try {
            MailAttachmentRecord current = attachmentRepository
                    .findAttachmentById(candidate.id())
                    .orElse(null);
            if (current == null
                    || current.status() != MailAttachmentStatus.DOWNLOADED
                    || current.downloadedAt() == null
                    || current.downloadedAt().isAfter(cutoff)) {
                return false;
            }
            if (current.localPath() != null && !current.localPath().isBlank()) {
                try {
                    storage.delete(current.localPath());
                } catch (RuntimeException ex) {
                    log.warn(
                            "Mail attachment retention could not delete file attachmentId={} "
                                    + "cause={}",
                            current.id(),
                            ex.getClass().getSimpleName());
                    return false;
                }
            }
            try {
                attachmentRepository.saveAttachment(current.withPurged());
            } catch (RuntimeException ex) {
                log.warn(
                        "Mail attachment retention could not persist purge attachmentId={} "
                                + "cause={}",
                        current.id(),
                        ex.getClass().getSimpleName());
                return false;
            }
            log.info(
                    "Mail attachment retention purged attachmentId={} status={}",
                    current.id(),
                    MailAttachmentStatus.PURGED);
            return true;
        } finally {
            lock.close();
        }
    }
}
