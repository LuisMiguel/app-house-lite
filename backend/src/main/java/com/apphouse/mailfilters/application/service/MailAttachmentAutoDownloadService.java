package com.apphouse.mailfilters.application.service;

import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadOutcome;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.port.in.MailAttachmentAutoDownloadUseCase;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Descarga programada de adjuntos de correos que coinciden con filtros activos. Itera cuentas
 * {@code CONNECTED} con lock por cuenta, reutiliza {@link MailMatcher} para localizar coincidencias
 * y solo procesa adjuntos en estado {@code NOT_DOWNLOADED}, {@code ERROR} o {@code PURGED},
 * deduplicados por cuenta y aislados entre sí. Nunca registra asunto, remitente ni nombres de
 * adjunto.
 */
public class MailAttachmentAutoDownloadService implements MailAttachmentAutoDownloadUseCase {

    private static final Logger log =
            LoggerFactory.getLogger(MailAttachmentAutoDownloadService.class);
    static final int PAGE_SIZE = 100;

    private final MailAccountRepository mailAccountRepository;
    private final MailFilterRepository mailFilterRepository;
    private final MailMatcher mailMatcher;
    private final MailMessageRepository mailMessageRepository;
    private final MailAttachmentLockPort lockPort;
    private final MailAttachmentDownloadUseCase downloadUseCase;

    public MailAttachmentAutoDownloadService(
            MailAccountRepository mailAccountRepository,
            MailFilterRepository mailFilterRepository,
            MailMatcher mailMatcher,
            MailMessageRepository mailMessageRepository,
            MailAttachmentLockPort lockPort,
            MailAttachmentDownloadUseCase downloadUseCase) {
        if (mailAccountRepository == null) {
            throw new IllegalArgumentException("MailAccountRepository is required");
        }
        if (mailFilterRepository == null) {
            throw new IllegalArgumentException("MailFilterRepository is required");
        }
        if (mailMatcher == null) {
            throw new IllegalArgumentException("MailMatcher is required");
        }
        if (mailMessageRepository == null) {
            throw new IllegalArgumentException("MailMessageRepository is required");
        }
        if (lockPort == null) {
            throw new IllegalArgumentException("MailAttachmentLockPort is required");
        }
        if (downloadUseCase == null) {
            throw new IllegalArgumentException("MailAttachmentDownloadUseCase is required");
        }
        this.mailAccountRepository = mailAccountRepository;
        this.mailFilterRepository = mailFilterRepository;
        this.mailMatcher = mailMatcher;
        this.mailMessageRepository = mailMessageRepository;
        this.lockPort = lockPort;
        this.downloadUseCase = downloadUseCase;
    }

    @Override
    public int downloadPendingMatches() {
        int totalDownloaded = 0;
        List<MailAccount> accounts =
                mailAccountRepository.findByStatus(MailAccountStatus.CONNECTED);
        if (accounts == null) {
            return 0;
        }
        for (MailAccount account : accounts) {
            if (account == null || account.id() == null) {
                continue;
            }
            Optional<MailAttachmentLock> acquired = lockPort.tryLockAccount(account.id());
            if (acquired.isEmpty()) {
                log.info(
                        "Mail attachment auto download skipped accountId={} reason=lock-held",
                        account.id());
                continue;
            }
            MailAttachmentLock lock = acquired.get();
            try {
                Counters counters = new Counters();
                processAccount(account, counters);
                totalDownloaded += counters.downloaded;
                log.info(
                        "Mail attachment auto download finished accountId={} processed={} "
                                + "downloaded={} failed={} skipped={}",
                        account.id(),
                        counters.processed,
                        counters.downloaded,
                        counters.failed,
                        counters.skipped);
            } catch (RuntimeException ex) {
                log.error(
                        "Mail attachment auto download failed accountId={} cause={}",
                        account.id(),
                        ex.getClass().getSimpleName());
            } finally {
                lock.close();
            }
        }
        return totalDownloaded;
    }

    private void processAccount(MailAccount account, Counters counters) {
        List<MailFilter> filters = mailFilterRepository.findActiveByAccountId(account.id());
        if (filters == null || filters.isEmpty()) {
            return;
        }
        Set<Long> seenAttachmentIds = new HashSet<>();
        for (MailFilter filter : filters) {
            if (filter == null) {
                continue;
            }
            try {
                processFilter(filter, seenAttachmentIds, counters);
            } catch (RuntimeException ex) {
                log.warn(
                        "Mail attachment auto download failed filterId={} cause={}",
                        filter.id(),
                        ex.getClass().getSimpleName());
            }
        }
    }

    private void processFilter(
            MailFilter filter, Set<Long> seenAttachmentIds, Counters counters) {
        int page = 0;
        while (true) {
            MailMatchPage matchPage = mailMatcher.findMatches(filter, page, PAGE_SIZE);
            if (matchPage == null
                    || matchPage.content() == null
                    || matchPage.content().isEmpty()) {
                return;
            }
            for (MailMessageRecord message : matchPage.content()) {
                if (message == null || message.id() == null) {
                    continue;
                }
                List<MailAttachmentRecord> attachments =
                        mailMessageRepository.findAttachmentsByMessageId(message.id());
                if (attachments == null) {
                    continue;
                }
                for (MailAttachmentRecord attachment : attachments) {
                    if (attachment == null || attachment.id() == null) {
                        continue;
                    }
                    if (!isPendingStatus(attachment.status())) {
                        continue;
                    }
                    if (!seenAttachmentIds.add(attachment.id())) {
                        continue;
                    }
                    downloadAttachment(attachment.id(), counters);
                }
            }
            page++;
            if (page >= matchPage.totalPages()) {
                return;
            }
        }
    }

    private void downloadAttachment(Long attachmentId, Counters counters) {
        counters.processed++;
        try {
            MailAttachmentDownloadOutcome outcome =
                    downloadUseCase.downloadIfNeeded(attachmentId);
            if (outcome == MailAttachmentDownloadOutcome.DOWNLOADED) {
                counters.downloaded++;
            } else if (outcome == MailAttachmentDownloadOutcome.ERROR) {
                counters.failed++;
            } else {
                counters.skipped++;
            }
        } catch (RuntimeException ex) {
            counters.failed++;
            log.warn(
                    "Mail attachment auto download failed attachmentId={} cause={}",
                    attachmentId,
                    ex.getClass().getSimpleName());
        }
    }

    private static boolean isPendingStatus(MailAttachmentStatus status) {
        return status == MailAttachmentStatus.NOT_DOWNLOADED
                || status == MailAttachmentStatus.ERROR
                || status == MailAttachmentStatus.PURGED;
    }

    private static final class Counters {
        private int processed;
        private int downloaded;
        private int failed;
        private int skipped;
    }
}
