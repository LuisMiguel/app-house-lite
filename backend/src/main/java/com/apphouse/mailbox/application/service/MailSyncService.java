package com.apphouse.mailbox.application.service;

import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountErrorReasons;
import com.apphouse.mailbox.domain.model.MailAccountInvalidStateException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessage;
import com.apphouse.mailbox.domain.model.MailMessagePart;
import com.apphouse.mailbox.domain.model.MailboxMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageQuery;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.MailMessageSummary;
import com.apphouse.mailbox.domain.model.MailSyncResult;
import com.apphouse.mailbox.domain.model.MailSyncState;
import com.apphouse.mailbox.domain.model.MailSyncStateView;
import com.apphouse.mailbox.domain.port.in.MailSyncUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailSyncAsyncExecutor;
import com.apphouse.mailbox.domain.port.out.MailSyncLock;
import com.apphouse.mailbox.domain.port.out.MailSyncLockPort;
import com.apphouse.mailbox.domain.port.out.MailSyncStateRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.model.MailSyncInProgressException;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Caso de uso de sincronización de metadatos y lista de adjuntos de cuentas Gmail
 * {@code CONNECTED}. Java puro: bloqueo por cuenta, marca de agua, fallos parciales y estado
 * persistido, sin registrar contenido de correos ni adjuntos.
 */
public class MailSyncService implements MailSyncUseCase {

    private static final Logger log = LoggerFactory.getLogger(MailSyncService.class);
    private static final String MODULE_CODE = DeclaredModule.MAILBOX.code();
    private static final int PAGE_SIZE = 500;
    private static final int RECONCILIATION_BATCH_SIZE = 100;
    private static final String REASON_LOCK_HELD = "lock-held";
    private static final String REASON_NOT_CONNECTED = "not-connected";
    private static final String REASON_TOKEN_UNAVAILABLE = "token-unavailable";
    private static final String REASON_TOKEN_REFRESH_FAILED = "token-refresh-failed";
    private static final String REASON_AUTH_REJECTED = "auth-rejected";
    private static final String REASON_LISTING_FAILED = "listing-failed";

    private final MailAccountRepository mailAccountRepository;
    private final MailMessageRepository mailMessageRepository;
    private final MailSyncStateRepository mailSyncStateRepository;
    private final MailSyncLockPort mailSyncLockPort;
    private final MailSyncAsyncExecutor mailSyncAsyncExecutor;
    private final MailboxAccessTokenProvider accessTokenProvider;
    private final MailboxGateway mailboxGateway;
    private final AuthorizationUseCase authorization;
    private final Clock clock;
    private final Instant firstSyncStartDate;

    public MailSyncService(
            MailAccountRepository mailAccountRepository,
            MailMessageRepository mailMessageRepository,
            MailSyncStateRepository mailSyncStateRepository,
            MailSyncLockPort mailSyncLockPort,
            MailSyncAsyncExecutor mailSyncAsyncExecutor,
            MailboxAccessTokenProvider accessTokenProvider,
            MailboxGateway mailboxGateway,
            AuthorizationUseCase authorization,
            Clock clock,
            Instant firstSyncStartDate) {
        this.mailAccountRepository = mailAccountRepository;
        this.mailMessageRepository = mailMessageRepository;
        this.mailSyncStateRepository = mailSyncStateRepository;
        this.mailSyncLockPort = mailSyncLockPort;
        this.mailSyncAsyncExecutor = mailSyncAsyncExecutor;
        this.accessTokenProvider = accessTokenProvider;
        this.mailboxGateway = mailboxGateway;
        this.authorization = authorization;
        this.clock = clock;
        this.firstSyncStartDate = firstSyncStartDate;
    }

    @Override
    public void triggerManualSync(String actorEmail, Long accountId) {
        AuthorizationContext context = authorization.authorizeModule(actorEmail, MODULE_CODE);
        MailAccount account = requireAccount(accountId);
        authorization.requireElementInScope(context, account.groupId());
        authorization.requireWrite(context);
        if (account.status() != MailAccountStatus.CONNECTED) {
            throw new MailAccountInvalidStateException(
                    "A mail account that is not CONNECTED cannot be synchronized: " + account.id());
        }
        MailSyncLock lock = mailSyncLockPort.tryLock(account.id())
                .orElseThrow(() -> new MailSyncInProgressException(
                        "Mail sync already in progress for account: " + account.id()));
        try {
            mailSyncAsyncExecutor.submit(() -> {
                try {
                    syncAccount(account.id());
                } catch (RuntimeException ex) {
                    log.error(
                            "Mail sync task failed accountId={} cause={}",
                            account.id(),
                            ex.getClass().getSimpleName());
                } finally {
                    lock.close();
                }
            });
        } catch (RuntimeException ex) {
            lock.close();
            throw ex;
        }
    }

    @Override
    public MailSyncStateView getSyncState(String actorEmail, Long accountId) {
        AuthorizationContext context = authorization.authorizeModule(actorEmail, MODULE_CODE);
        MailAccount account = requireAccount(accountId);
        authorization.requireElementInScope(context, account.groupId());
        boolean inProgress = mailSyncLockPort.isLocked(account.id());
        return mailSyncStateRepository.findByAccountId(account.id())
                .map(state -> new MailSyncStateView(
                        state.accountId(),
                        state.watermark(),
                        state.lastSyncAt(),
                        state.result(),
                        state.newMessagesCount(),
                        inProgress))
                .orElseGet(() -> MailSyncStateView.neverSynced(account.id(), inProgress));
    }

    @Override
    public int syncConnectedAccounts() {
        int processed = 0;
        for (MailAccount account : mailAccountRepository.findByStatus(
                MailAccountStatus.CONNECTED)) {
            if (account == null || account.id() == null) {
                continue;
            }
            Optional<MailSyncLock> acquired = mailSyncLockPort.tryLock(account.id());
            if (acquired.isEmpty()) {
                log.info(
                        "Mail sync skipped accountId={} reason={}", account.id(), REASON_LOCK_HELD);
                continue;
            }
            MailSyncLock lock = acquired.get();
            try {
                syncAccount(account.id());
                processed++;
            } catch (RuntimeException ex) {
                log.error(
                        "Mail sync failed accountId={} cause={}",
                        account.id(),
                        ex.getClass().getSimpleName());
            } finally {
                lock.close();
            }
        }
        return processed;
    }

    private void syncAccount(Long accountId) {
        Instant now = clock.instant();
        Optional<MailAccount> maybeAccount = mailAccountRepository.findById(accountId);
        if (maybeAccount.isEmpty()
                || maybeAccount.get().status() != MailAccountStatus.CONNECTED) {
            log.info(
                    "Mail sync skipped accountId={} reason={}",
                    accountId,
                    REASON_NOT_CONNECTED);
            return;
        }
        MailAccount account = maybeAccount.get();
        Optional<MailSyncState> previousState = mailSyncStateRepository.findByAccountId(accountId);
        Instant previousWatermark = previousState.map(MailSyncState::watermark).orElse(null);

        MailboxAccessTokenProvider.Result tokenResult =
                accessTokenProvider.provide(accountId, account);
        if (!tokenResult.isSuccess()) {
            switch (tokenResult.failure()) {
                case AUTH_REJECTED -> {
                    markAccountError(
                            account, MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED, now);
                    saveFailedState(accountId, previousState, previousWatermark, now);
                    log.warn(
                            "Mail sync finished accountId={} result={} reason={}",
                            accountId,
                            MailSyncResult.FAILED,
                            REASON_AUTH_REJECTED);
                }
                case TOKEN_UNAVAILABLE -> {
                    saveFailedState(accountId, previousState, previousWatermark, now);
                    log.warn(
                            "Mail sync finished accountId={} result={} reason={}",
                            accountId,
                            MailSyncResult.FAILED,
                            REASON_TOKEN_UNAVAILABLE);
                }
                case REFRESH_FAILED -> {
                    saveFailedState(accountId, previousState, previousWatermark, now);
                    log.warn(
                            "Mail sync finished accountId={} result={} reason={}",
                            accountId,
                            MailSyncResult.FAILED,
                            REASON_TOKEN_REFRESH_FAILED);
                }
            }
            return;
        }
        String accessToken = tokenResult.accessToken();

        boolean incremental = previousWatermark != null;
        String search = buildSearch(incremental, previousWatermark);
        List<MailMessageSummary> summaries = new ArrayList<>();
        try {
            collectSummaries(accessToken, search, summaries);
        } catch (GoogleAuthRejectedException ex) {
            markAccountError(account, MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED, now);
            saveFailedState(accountId, previousState, previousWatermark, now);
            log.warn(
                    "Mail sync finished accountId={} result={} reason={}",
                    accountId,
                    MailSyncResult.FAILED,
                    REASON_AUTH_REJECTED);
            return;
        } catch (RuntimeException ex) {
            saveFailedState(accountId, previousState, previousWatermark, now);
            log.warn(
                    "Mail sync finished accountId={} result={} reason={} cause={}",
                    accountId,
                    MailSyncResult.FAILED,
                    REASON_LISTING_FAILED,
                    ex.getClass().getSimpleName());
            return;
        }

        boolean reconciledNow = false;
        if (previousState.map(MailSyncState::attachmentsReconciledAt).orElse(null) == null) {
            reconciledNow = reconcileExistingMessages(accountId, accessToken);
        }

        List<MailMessageSummary> candidates = summaries.stream()
                .filter(summary -> include(
                        summary, incremental, previousWatermark, firstSyncStartDate))
                .sorted(Comparator
                        .comparing(
                                MailMessageSummary::receivedAt,
                                Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(
                                MailMessageSummary::messageId,
                                Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();

        int newMessages = 0;
        int failedMessages = 0;
        boolean watermarkFrozen = false;
        Instant safeWatermark = previousWatermark;
        for (MailMessageSummary summary : candidates) {
            try {
                if (hasText(summary.messageId())
                        && mailMessageRepository.existsByAccountIdAndGmailMessageId(
                                accountId, summary.messageId())) {
                    continue;
                }
                List<MailAttachmentRecord> attachments = extractAttachments(
                        accountId, summary.messageId(), summary.parts());
                MailMessageRecord record = toRecord(
                        accountId, summary, now, !attachments.isEmpty());
                mailMessageRepository.saveMessageWithAttachments(record, attachments);
                newMessages++;
                if (!watermarkFrozen) {
                    safeWatermark = record.receivedAt();
                }
            } catch (RuntimeException ex) {
                failedMessages++;
                watermarkFrozen = true;
                log.warn(
                        "Mail sync failed to store message accountId={} gmailMessageId={} cause={}",
                        accountId,
                        summary.messageId(),
                        ex.getClass().getSimpleName());
            }
        }

        MailSyncResult result = failedMessages > 0 ? MailSyncResult.PARTIAL : MailSyncResult.SUCCESS;
        MailSyncState newState;
        if (previousState.isPresent()) {
            newState = previousState.get().withOutcome(
                    safeWatermark, now, result, newMessages);
        } else {
            newState = new MailSyncState(
                    accountId, safeWatermark, now, result, newMessages);
        }
        if (reconciledNow) {
            newState = newState.withAttachmentsReconciledAt(now);
        }
        mailSyncStateRepository.save(newState);
        log.info(
                "Mail sync finished accountId={} result={} newMessagesCount={} failedMessages={}",
                accountId,
                result,
                newMessages,
                failedMessages);
    }

    private boolean reconcileExistingMessages(Long accountId, String accessToken) {
        int reconciledCount = 0;
        int failedCount = 0;
        Long afterId = null;
        while (true) {
            List<MailMessageRecord> batch;
            try {
                batch = mailMessageRepository.findReconciliationCandidates(
                        accountId, afterId, RECONCILIATION_BATCH_SIZE);
            } catch (RuntimeException ex) {
                log.warn(
                        "Mail sync could not load attachment reconciliation candidates "
                                + "accountId={} cause={}",
                        accountId,
                        ex.getClass().getSimpleName());
                return false;
            }
            if (batch == null || batch.isEmpty()) {
                break;
            }
            Long lastId = null;
            for (MailMessageRecord candidate : batch) {
                if (candidate == null || candidate.id() == null) {
                    continue;
                }
                lastId = candidate.id();
                reconciledCount++;
                try {
                    MailMessage message = mailboxGateway.getMessage(
                            accessToken, candidate.gmailMessageId());
                    List<MailAttachmentRecord> attachments = extractAttachments(
                            accountId,
                            candidate.gmailMessageId(),
                            message == null ? List.of() : message.parts());
                    mailMessageRepository.reconcileMessageAttachments(
                            candidate.id(), !attachments.isEmpty(), attachments);
                } catch (RuntimeException ex) {
                    failedCount++;
                    log.warn(
                            "Mail sync failed to reconcile message accountId={} "
                                    + "gmailMessageId={} cause={}",
                            accountId,
                            candidate.gmailMessageId(),
                            ex.getClass().getSimpleName());
                }
            }
            if (lastId == null || batch.size() < RECONCILIATION_BATCH_SIZE) {
                break;
            }
            afterId = lastId;
        }
        log.info(
                "Mail sync attachment reconciliation finished accountId={} candidates={} "
                        + "failed={}",
                accountId,
                reconciledCount,
                failedCount);
        return failedCount == 0;
    }

    private void saveFailedState(
            Long accountId,
            Optional<MailSyncState> previousState,
            Instant previousWatermark,
            Instant now) {
        MailSyncState state = previousState
                .map(previous -> previous.withOutcome(
                        previousWatermark, now, MailSyncResult.FAILED, 0))
                .orElseGet(() -> new MailSyncState(
                        accountId, previousWatermark, now, MailSyncResult.FAILED, 0));
        mailSyncStateRepository.save(state);
    }

    private void markAccountError(MailAccount account, String reason, Instant now) {
        try {
            mailAccountRepository.save(account.markError(reason, now));
        } catch (RuntimeException ex) {
            log.warn(
                    "Mail sync could not mark account ERROR accountId={} cause={}",
                    account.id(),
                    ex.getClass().getSimpleName());
        }
    }

    private String buildSearch(boolean incremental, Instant previousWatermark) {
        if (incremental) {
            return "after:" + previousWatermark.getEpochSecond();
        }
        if (firstSyncStartDate != null) {
            return "after:" + firstSyncStartDate.getEpochSecond();
        }
        return null;
    }

    private void collectSummaries(
            String accessToken, String search, List<MailMessageSummary> out) {
        String pageToken = null;
        Set<String> seenTokens = new HashSet<>();
        while (true) {
            MailboxMessagePage page = mailboxGateway.listMessages(
                    accessToken, new MailMessageQuery(search, PAGE_SIZE, pageToken));
            if (page == null) {
                return;
            }
            if (page.messages() != null) {
                page.messages().stream()
                        .filter(Objects::nonNull)
                        .forEach(out::add);
            }
            String next = page.nextPageToken();
            if (!hasText(next) || next.equals(pageToken) || !seenTokens.add(next)) {
                return;
            }
            pageToken = next;
        }
    }

    private static boolean include(
            MailMessageSummary summary,
            boolean incremental,
            Instant watermark,
            Instant firstStart) {
        Instant receivedAt = summary.receivedAt();
        if (incremental) {
            return receivedAt == null || receivedAt.isAfter(watermark);
        }
        if (firstStart != null) {
            return receivedAt == null || !receivedAt.isBefore(firstStart);
        }
        return true;
    }

    private static MailMessageRecord toRecord(
            Long accountId, MailMessageSummary summary, Instant now, boolean hasAttachments) {
        return new MailMessageRecord(
                null,
                accountId,
                summary.messageId(),
                summary.threadId(),
                summary.sender(),
                summary.recipients(),
                summary.subject(),
                summary.receivedAt(),
                now,
                hasAttachments,
                summary.snippet());
    }

    private List<MailAttachmentRecord> extractAttachments(
            Long accountId, String gmailMessageId, List<MailMessagePart> parts) {
        List<MailAttachmentRecord> attachments = new ArrayList<>();
        collectAttachments(parts, accountId, gmailMessageId, attachments);
        return attachments;
    }

    private void collectAttachments(
            List<MailMessagePart> parts,
            Long accountId,
            String gmailMessageId,
            List<MailAttachmentRecord> out) {
        if (parts == null) {
            return;
        }
        for (MailMessagePart part : parts) {
            if (part == null) {
                continue;
            }
            if (hasText(part.filename()) || hasText(part.attachmentId())) {
                if (!hasText(part.partId())) {
                    log.warn(
                            "Mail sync skipped attachment without partId accountId={} "
                                    + "gmailMessageId={}",
                            accountId,
                            gmailMessageId);
                } else {
                    out.add(new MailAttachmentRecord(
                            null,
                            null,
                            part.partId(),
                            part.attachmentId(),
                            part.filename(),
                            part.mimeType(),
                            part.sizeBytes(),
                            null,
                            null,
                            MailAttachmentStatus.NOT_DOWNLOADED,
                            null,
                            null));
                }
            }
            if (part.children() != null && !part.children().isEmpty()) {
                collectAttachments(part.children(), accountId, gmailMessageId, out);
            }
        }
    }

    private MailAccount requireAccount(Long accountId) {
        if (accountId == null) {
            throw new MailAccountNotFoundException("Mail account id is required");
        }
        return mailAccountRepository.findById(accountId)
                .orElseThrow(() -> new MailAccountNotFoundException(
                        "Mail account not found: " + accountId));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
