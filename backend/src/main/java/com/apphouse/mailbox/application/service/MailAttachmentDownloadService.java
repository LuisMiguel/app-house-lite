package com.apphouse.mailbox.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountNotAvailableException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailAttachmentContent;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadException;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadOutcome;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadTimeoutException;
import com.apphouse.mailbox.domain.model.MailAttachmentErrorReasons;
import com.apphouse.mailbox.domain.model.MailAttachmentNotFoundException;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentSettings;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Caso de uso de descarga de adjuntos bajo demanda de un usuario y de forma desatendida. Java puro:
 * valida autorización/alcance, sirve ficheros locales si existen, coordina la descarga con lock por
 * adjunto, aplica timeout y límite de tamaño, persiste errores con motivo y audita las descargas de
 * usuario. Nunca registra contenido, nombre, ruta local ni tokens.
 */
public class MailAttachmentDownloadService implements MailAttachmentDownloadUseCase {

    private static final Logger log = LoggerFactory.getLogger(MailAttachmentDownloadService.class);
    private static final String MODULE_CODE = DeclaredModule.MAILBOX.code();
    private static final long DEFAULT_LOCK_POLL_MILLIS = 50L;

    private final MailAttachmentRepository attachmentRepository;
    private final MailAccountRepository accountRepository;
    private final MailMessageRepository messageRepository;
    private final MailboxGateway mailboxGateway;
    private final MailboxAccessTokenProvider accessTokenProvider;
    private final MailAttachmentStoragePort storage;
    private final MailAttachmentLockPort lockPort;
    private final MailAttachmentSettings settings;
    private final AuthorizationUseCase authorization;
    private final AuditLogRecorder auditLogRecorder;
    private final Executor executor;
    private final Clock clock;
    private final long lockPollMillis;

    public MailAttachmentDownloadService(
            MailAttachmentRepository attachmentRepository,
            MailAccountRepository accountRepository,
            MailMessageRepository messageRepository,
            MailboxGateway mailboxGateway,
            MailboxAccessTokenProvider accessTokenProvider,
            MailAttachmentStoragePort storage,
            MailAttachmentLockPort lockPort,
            MailAttachmentSettings settings,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            Executor executor,
            Clock clock) {
        this(
                attachmentRepository,
                accountRepository,
                messageRepository,
                mailboxGateway,
                accessTokenProvider,
                storage,
                lockPort,
                settings,
                authorization,
                auditLogRecorder,
                executor,
                clock,
                DEFAULT_LOCK_POLL_MILLIS);
    }

    MailAttachmentDownloadService(
            MailAttachmentRepository attachmentRepository,
            MailAccountRepository accountRepository,
            MailMessageRepository messageRepository,
            MailboxGateway mailboxGateway,
            MailboxAccessTokenProvider accessTokenProvider,
            MailAttachmentStoragePort storage,
            MailAttachmentLockPort lockPort,
            MailAttachmentSettings settings,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            Executor executor,
            Clock clock,
            long lockPollMillis) {
        requireNonNull(attachmentRepository, "MailAttachmentRepository");
        requireNonNull(accountRepository, "MailAccountRepository");
        requireNonNull(messageRepository, "MailMessageRepository");
        requireNonNull(mailboxGateway, "MailboxGateway");
        requireNonNull(accessTokenProvider, "MailboxAccessTokenProvider");
        requireNonNull(storage, "MailAttachmentStoragePort");
        requireNonNull(lockPort, "MailAttachmentLockPort");
        requireNonNull(settings, "MailAttachmentSettings");
        requireNonNull(authorization, "AuthorizationUseCase");
        requireNonNull(auditLogRecorder, "AuditLogRecorder");
        requireNonNull(executor, "Executor");
        requireNonNull(clock, "Clock");
        if (lockPollMillis <= 0) {
            throw new IllegalArgumentException("Lock poll millis must be positive");
        }
        this.attachmentRepository = attachmentRepository;
        this.accountRepository = accountRepository;
        this.messageRepository = messageRepository;
        this.mailboxGateway = mailboxGateway;
        this.accessTokenProvider = accessTokenProvider;
        this.storage = storage;
        this.lockPort = lockPort;
        this.settings = settings;
        this.authorization = authorization;
        this.auditLogRecorder = auditLogRecorder;
        this.executor = executor;
        this.clock = clock;
        this.lockPollMillis = lockPollMillis;
    }

    @Override
    public MailAttachmentContent downloadForUser(String actorEmail, Long attachmentId) {
        AuthorizationContext context = authorization.authorizeModule(actorEmail, MODULE_CODE);
        authorization.requireScopeAvailable(context);
        Resolved resolved = resolveAttachment(attachmentId);
        authorization.requireElementInScope(context, resolved.account().groupId());

        Optional<byte[]> localBytes = loadLocalBytes(resolved.record());
        if (localBytes.isPresent()) {
            MailAttachmentContent content = localContent(resolved.record(), localBytes.get());
            recordAudit(context, resolved.account(), content);
            return content;
        }

        requireConnected(resolved.account());
        LockWaitResult waitResult = acquireAttachmentLockWaiting(attachmentId);
        if (waitResult.content() != null) {
            recordAudit(context, resolved.account(), waitResult.content());
            return waitResult.content();
        }
        MailAttachmentLock lock = waitResult.lock();
        try {
            Resolved fresh = resolveAttachment(attachmentId);
            Optional<byte[]> freshBytes = loadLocalBytes(fresh.record());
            if (freshBytes.isPresent()) {
                MailAttachmentContent content = localContent(fresh.record(), freshBytes.get());
                recordAudit(context, fresh.account(), content);
                return content;
            }
            requireConnected(fresh.account());
            MailAttachmentContent content =
                    executeDownloadAndWait(fresh.record(), fresh.message(), fresh.account());
            log.info(
                    "Mail attachment download served attachmentId={} source={} status={} sizeBytes={}",
                    content.attachmentId(),
                    "GMAIL",
                    MailAttachmentStatus.DOWNLOADED,
                    content.sizeBytes());
            recordAudit(context, fresh.account(), content);
            return content;
        } catch (MailAttachmentDownloadTimeoutException ex) {
            throw ex;
        } catch (DownloadFailure ex) {
            throw new MailAttachmentDownloadException("Attachment download failed", ex);
        } finally {
            lock.close();
        }
    }

    @Override
    public MailAttachmentDownloadOutcome downloadIfNeeded(Long attachmentId) {
        if (attachmentId == null) {
            log.warn("Mail attachment auto download skipped reason=invalid-id");
            return MailAttachmentDownloadOutcome.SKIPPED;
        }
        try {
            Resolved resolved = resolveAttachment(attachmentId);
            if (resolved.account().status() != MailAccountStatus.CONNECTED) {
                log.info(
                        "Mail attachment auto download skipped attachmentId={} reason=not-connected",
                        attachmentId);
                return MailAttachmentDownloadOutcome.SKIPPED;
            }
            if (loadLocalBytes(resolved.record()).isPresent()) {
                log.info(
                        "Mail attachment auto download skipped attachmentId={} reason=already-downloaded",
                        attachmentId);
                return MailAttachmentDownloadOutcome.SKIPPED;
            }
            Optional<MailAttachmentLock> acquired = lockPort.tryLockAttachment(attachmentId);
            if (acquired.isEmpty()) {
                log.info(
                        "Mail attachment auto download skipped attachmentId={} reason=lock-held",
                        attachmentId);
                return MailAttachmentDownloadOutcome.SKIPPED;
            }
            MailAttachmentLock lock = acquired.get();
            try {
                Resolved fresh = resolveAttachment(attachmentId);
                if (fresh.account().status() != MailAccountStatus.CONNECTED) {
                    log.info(
                            "Mail attachment auto download skipped attachmentId={} "
                                    + "reason=not-connected",
                            attachmentId);
                    return MailAttachmentDownloadOutcome.SKIPPED;
                }
                if (loadLocalBytes(fresh.record()).isPresent()) {
                    log.info(
                            "Mail attachment auto download skipped attachmentId={} "
                                    + "reason=already-downloaded",
                            attachmentId);
                    return MailAttachmentDownloadOutcome.SKIPPED;
                }
                MailAttachmentContent content =
                        executeDownloadAndWait(fresh.record(), fresh.message(), fresh.account());
                log.info(
                        "Mail attachment auto download completed attachmentId={} status={} "
                                + "sizeBytes={}",
                        attachmentId,
                        MailAttachmentStatus.DOWNLOADED,
                        content.sizeBytes());
                return MailAttachmentDownloadOutcome.DOWNLOADED;
            } catch (MailAttachmentDownloadTimeoutException ex) {
                log.warn(
                        "Mail attachment auto download failed attachmentId={} reason={}",
                        attachmentId,
                        MailAttachmentErrorReasons.DOWNLOAD_TIMEOUT);
                return MailAttachmentDownloadOutcome.ERROR;
            } catch (DownloadFailure ex) {
                log.warn(
                        "Mail attachment auto download failed attachmentId={} reason={}",
                        attachmentId,
                        ex.reason);
                return MailAttachmentDownloadOutcome.ERROR;
            } catch (RuntimeException ex) {
                log.warn(
                        "Mail attachment auto download failed attachmentId={} cause={}",
                        attachmentId,
                        ex.getClass().getSimpleName());
                return MailAttachmentDownloadOutcome.ERROR;
            } finally {
                lock.close();
            }
        } catch (MailAttachmentNotFoundException ex) {
            log.info(
                    "Mail attachment auto download skipped attachmentId={} reason=not-found",
                    attachmentId);
            return MailAttachmentDownloadOutcome.SKIPPED;
        } catch (RuntimeException ex) {
            log.warn(
                    "Mail attachment auto download skipped attachmentId={} cause={}",
                    attachmentId,
                    ex.getClass().getSimpleName());
            return MailAttachmentDownloadOutcome.ERROR;
        }
    }

    /**
     * Espera al lock del adjunto hasta el timeout configurable. Si otro proceso completa la
     * descarga durante la espera devuelve el contenido local sin lock.
     */
    private LockWaitResult acquireAttachmentLockWaiting(Long attachmentId) {
        long deadline = System.nanoTime() + settings.downloadTimeout().toNanos();
        while (true) {
            Optional<MailAttachmentLock> acquired = lockPort.tryLockAttachment(attachmentId);
            if (acquired.isPresent()) {
                return new LockWaitResult(acquired.get(), null);
            }
            Optional<MailAttachmentRecord> current =
                    attachmentRepository.findAttachmentById(attachmentId);
            if (current.isPresent()) {
                Optional<byte[]> bytes = loadLocalBytes(current.get());
                if (bytes.isPresent()) {
                    return new LockWaitResult(null, localContent(current.get(), bytes.get()));
                }
            }
            long remainingNanos = deadline - System.nanoTime();
            if (remainingNanos <= 0) {
                log.warn(
                        "Mail attachment download timeout waiting for lock attachmentId={} reason={}",
                        attachmentId,
                        MailAttachmentErrorReasons.DOWNLOAD_TIMEOUT);
                throw new MailAttachmentDownloadTimeoutException(
                        "Attachment download lock wait timed out");
            }
            long sleepMillis = Math.max(
                    1L, Math.min(lockPollMillis, TimeUnit.NANOSECONDS.toMillis(remainingNanos)));
            try {
                Thread.sleep(sleepMillis);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new MailAttachmentDownloadTimeoutException(
                        "Attachment download lock wait interrupted");
            }
        }
    }

    private MailAttachmentContent localContent(MailAttachmentRecord record, byte[] bytes) {
        log.info(
                "Mail attachment download served attachmentId={} source={} status={} sizeBytes={}",
                record.id(),
                "LOCAL",
                MailAttachmentStatus.DOWNLOADED,
                bytes.length);
        return new MailAttachmentContent(
                record.id(), record.filename(), record.mimeType(), bytes, bytes.length);
    }

    private Optional<byte[]> loadLocalBytes(MailAttachmentRecord record) {
        if (record.status() != MailAttachmentStatus.DOWNLOADED) {
            return Optional.empty();
        }
        String localPath = record.localPath();
        if (localPath == null || localPath.isBlank()) {
            return Optional.empty();
        }
        try {
            if (!storage.exists(localPath)) {
                return Optional.empty();
            }
            return Optional.of(storage.read(localPath));
        } catch (RuntimeException ex) {
            log.warn(
                    "Mail attachment local storage unavailable attachmentId={} cause={}",
                    record.id(),
                    ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private MailAttachmentContent executeDownloadAndWait(
            MailAttachmentRecord record, MailMessageRecord message, MailAccount account) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        FutureTask<TaskResult> task = new FutureTask<>(
                () -> downloadTask(record, message, account, cancelled));
        try {
            executor.execute(task);
        } catch (RuntimeException ex) {
            markError(record, MailAttachmentErrorReasons.DOWNLOAD_CANCELLED);
            throw new DownloadFailure(
                    MailAttachmentErrorReasons.DOWNLOAD_CANCELLED, ex);
        }
        try {
            TaskResult result = task.get(settings.downloadTimeout().toNanos(), TimeUnit.NANOSECONDS);
            return contentOf(result.record(), result.content());
        } catch (TimeoutException ex) {
            cancelled.set(true);
            boolean cancelledTask = task.cancel(true);
            if (!cancelledTask && task.isDone()) {
                try {
                    TaskResult completed = task.get();
                    return contentOf(completed.record(), completed.content());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (Exception ignored) {
                    // The task did not complete successfully; it will be marked as ERROR.
                }
            }
            markError(record, MailAttachmentErrorReasons.DOWNLOAD_TIMEOUT);
            log.warn(
                    "Mail attachment download timeout attachmentId={} reason={}",
                    record.id(),
                    MailAttachmentErrorReasons.DOWNLOAD_TIMEOUT);
            throw new MailAttachmentDownloadTimeoutException("Attachment download timed out");
        } catch (InterruptedException ex) {
            cancelled.set(true);
            task.cancel(true);
            Thread.currentThread().interrupt();
            markError(record, MailAttachmentErrorReasons.DOWNLOAD_CANCELLED);
            throw new MailAttachmentDownloadException("Attachment download interrupted", ex);
        } catch (CancellationException ex) {
            markError(record, MailAttachmentErrorReasons.DOWNLOAD_CANCELLED);
            throw new DownloadFailure(MailAttachmentErrorReasons.DOWNLOAD_CANCELLED, ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof DownloadFailure failure) {
                markError(record, failure.reason);
                throw failure;
            }
            markError(record, MailAttachmentErrorReasons.GMAIL_DOWNLOAD_FAILED);
            throw new DownloadFailure(
                    MailAttachmentErrorReasons.GMAIL_DOWNLOAD_FAILED, cause);
        }
    }

    private TaskResult downloadTask(
            MailAttachmentRecord record,
            MailMessageRecord message,
            MailAccount account,
            AtomicBoolean cancelled) {
        if (cancelled.get() || Thread.currentThread().isInterrupted()) {
            throw new DownloadFailure(MailAttachmentErrorReasons.DOWNLOAD_CANCELLED);
        }
        MailboxAccessTokenProvider.Result tokenResult =
                accessTokenProvider.provide(account.id(), account);
        if (!tokenResult.isSuccess()) {
            String reason = tokenResult.failure()
                            == MailboxAccessTokenProvider.Failure.AUTH_REJECTED
                    ? MailAttachmentErrorReasons.GMAIL_AUTH_REJECTED
                    : MailAttachmentErrorReasons.TOKEN_UNAVAILABLE;
            throw new DownloadFailure(reason);
        }
        MailAttachment attachment;
        try {
            attachment = mailboxGateway.downloadAttachment(
                    tokenResult.accessToken(), message.gmailMessageId(), record.partId());
        } catch (GoogleAuthRejectedException ex) {
            throw new DownloadFailure(MailAttachmentErrorReasons.GMAIL_AUTH_REJECTED, ex);
        } catch (RuntimeException ex) {
            throw new DownloadFailure(MailAttachmentErrorReasons.GMAIL_DOWNLOAD_FAILED, ex);
        }
        if (attachment == null || attachment.content() == null) {
            throw new DownloadFailure(MailAttachmentErrorReasons.GMAIL_DOWNLOAD_FAILED);
        }
        byte[] content = attachment.content();
        if (content.length > settings.maxSizeBytes()) {
            throw new DownloadFailure(MailAttachmentErrorReasons.SIZE_LIMIT_EXCEEDED);
        }
        if (cancelled.get() || Thread.currentThread().isInterrupted()) {
            throw new DownloadFailure(MailAttachmentErrorReasons.DOWNLOAD_CANCELLED);
        }
        String storeFilename = hasText(record.filename())
                ? record.filename()
                : attachment.filename();
        String relativePath;
        try {
            relativePath = storage.store(
                    account.id(), message.id(), record.id(), storeFilename, content);
        } catch (RuntimeException ex) {
            throw new DownloadFailure(MailAttachmentErrorReasons.STORAGE_FAILED, ex);
        }
        if (cancelled.get() || Thread.currentThread().isInterrupted()) {
            deleteStoredQuietly(relativePath);
            throw new DownloadFailure(MailAttachmentErrorReasons.DOWNLOAD_CANCELLED);
        }
        String sha256 = sha256Hex(content);
        MailAttachmentRecord updated = record.withDownloaded(
                relativePath, sha256, content.length, clock.instant());
        try {
            updated = attachmentRepository.saveAttachment(updated);
        } catch (RuntimeException ex) {
            deleteStoredQuietly(relativePath);
            throw new DownloadFailure(MailAttachmentErrorReasons.STORAGE_FAILED, ex);
        }
        return new TaskResult(updated, content);
    }

    private MailAttachmentContent contentOf(MailAttachmentRecord record, byte[] content) {
        return new MailAttachmentContent(
                record.id(), record.filename(), record.mimeType(), content, content.length);
    }

    private void deleteStoredQuietly(String relativePath) {
        try {
            storage.delete(relativePath);
        } catch (RuntimeException ignored) {
            // Best effort cleanup after a cancelled or failed metadata update.
        }
    }

    private void markError(MailAttachmentRecord record, String reason) {
        try {
            attachmentRepository.saveAttachment(record.withError(reason));
        } catch (RuntimeException ex) {
            log.warn(
                    "Mail attachment error could not be persisted attachmentId={} reason={} cause={}",
                    record.id(),
                    reason,
                    ex.getClass().getSimpleName());
        }
    }

    private Resolved resolveAttachment(Long attachmentId) {
        if (attachmentId == null) {
            throw new MailAttachmentNotFoundException("Mail attachment id is required");
        }
        MailAttachmentRecord record = attachmentRepository.findAttachmentById(attachmentId)
                .orElseThrow(() -> new MailAttachmentNotFoundException(
                        "Mail attachment not found: " + attachmentId));
        if (record.messageId() == null) {
            throw new MailAttachmentNotFoundException(
                    "Mail attachment message not found: " + attachmentId);
        }
        MailMessageRecord message = messageRepository.findById(record.messageId())
                .orElseThrow(() -> new MailAttachmentNotFoundException(
                        "Mail attachment message not found: " + attachmentId));
        MailAccount account = accountRepository.findById(message.accountId())
                .orElseThrow(() -> new MailAttachmentNotFoundException(
                        "Mail attachment account not found: " + attachmentId));
        return new Resolved(record, message, account);
    }

    private static void requireConnected(MailAccount account) {
        if (account.status() != MailAccountStatus.CONNECTED) {
            throw new MailAccountNotAvailableException(
                    "Mail account is not available: " + account.id());
        }
    }

    private void recordAudit(
            AuthorizationContext context, MailAccount account, MailAttachmentContent content) {
        try {
            Map<String, Object> newValue = new LinkedHashMap<>();
            newValue.put("status", MailAttachmentStatus.DOWNLOADED.name());
            newValue.put("sizeBytes", content.sizeBytes());
            auditLogRecorder.record(new AuditEvent(
                    context.actor().id(),
                    AuditActions.MAIL_ATTACHMENT_DOWNLOADED,
                    AuditEntityTypes.MAIL_ATTACHMENT,
                    content.attachmentId(),
                    account.groupId(),
                    null,
                    newValue,
                    clock.instant()));
        } catch (RuntimeException ex) {
            log.warn(
                    "Mail attachment audit could not be recorded attachmentId={} cause={}",
                    content.attachmentId(),
                    ex.getClass().getSimpleName());
        }
    }

    private static String sha256Hex(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static void requireNonNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required");
        }
    }

    private record Resolved(
            MailAttachmentRecord record, MailMessageRecord message, MailAccount account) {
    }

    private static final class TaskResult {

        private final MailAttachmentRecord record;
        private final byte[] content;

        private TaskResult(MailAttachmentRecord record, byte[] content) {
            this.record = record;
            this.content = content;
        }

        private MailAttachmentRecord record() {
            return record;
        }

        private byte[] content() {
            return content;
        }
    }

    private record LockWaitResult(MailAttachmentLock lock, MailAttachmentContent content) {
    }

    private static final class DownloadFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;
        private final String reason;

        private DownloadFailure(String reason) {
            super(reason);
            this.reason = reason;
        }

        private DownloadFailure(String reason, Throwable cause) {
            super(reason, cause);
            this.reason = reason;
        }
    }
}
