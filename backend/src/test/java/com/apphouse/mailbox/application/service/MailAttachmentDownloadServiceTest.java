package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ScopeType;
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
import com.apphouse.mailbox.domain.model.MailboxGatewayException;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLock;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailAttachmentDownloadServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String ACTOR = "admin@example.com";
    private static final String MODULE = DeclaredModule.MAILBOX.code();
    private static final long ACCOUNT_ID = 7L;
    private static final long MESSAGE_ID = 11L;
    private static final long ATTACHMENT_ID = 21L;
    private static final long GROUP_ID = 3L;
    private static final String ACCESS = "access-token";
    private static final String LOCAL_PATH = "7/11/21/invoice.pdf";
    private static final String SHA_ABC =
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private static final byte[] ABC = "abc".getBytes(StandardCharsets.UTF_8);

    private static final AuthorizationContext CONTEXT = new AuthorizationContext(
            new User(1L, ACTOR, "Admin", "User", UserStatus.APPROVED, GROUP_ID, NOW, NOW, null),
            ModuleRole.ADMIN,
            ScopeType.GROUP_SUBTREE,
            new AccessScope(Set.of(GROUP_ID), false));

    private final MailAttachmentRepository attachmentRepository =
            mock(MailAttachmentRepository.class);
    private final MailAccountRepository accountRepository = mock(MailAccountRepository.class);
    private final MailMessageRepository messageRepository = mock(MailMessageRepository.class);
    private final MailboxGateway mailboxGateway = mock(MailboxGateway.class);
    private final MailboxAccessTokenProvider tokenProvider =
            mock(MailboxAccessTokenProvider.class);
    private final MailAttachmentStoragePort storage = mock(MailAttachmentStoragePort.class);
    private final MailAttachmentLockPort lockPort = mock(MailAttachmentLockPort.class);
    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final AuditLogRecorder auditLogRecorder = mock(AuditLogRecorder.class);
    private final MailAttachmentLock lock = mock(MailAttachmentLock.class);
    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        executor = Executors.newCachedThreadPool();
        given(authorization.authorizeModule(ACTOR, MODULE)).willReturn(CONTEXT);
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(notDownloaded()));
        given(messageRepository.findById(MESSAGE_ID))
                .willReturn(Optional.of(message()));
        given(accountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(account(MailAccountStatus.CONNECTED)));
        given(attachmentRepository.saveAttachment(any()))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(tokenProvider.provide(any(), any()))
                .willReturn(MailboxAccessTokenProvider.Result.success(ACCESS));
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.of(lock));
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    void downloadForUserServesDownloadedLocalFileAndAudits() {
        MailAttachmentRecord downloaded = downloaded();
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(downloaded));
        given(storage.exists(LOCAL_PATH)).willReturn(true);
        given(storage.read(LOCAL_PATH)).willReturn(ABC);

        MailAttachmentContent content =
                service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID);

        assertThat(content.attachmentId()).isEqualTo(ATTACHMENT_ID);
        assertThat(content.filename()).isEqualTo("invoice.pdf");
        assertThat(content.mimeType()).isEqualTo("application/pdf");
        assertThat(content.content()).isEqualTo(ABC);
        assertThat(content.sizeBytes()).isEqualTo(3L);
        verifyNoInteractions(mailboxGateway, tokenProvider, lockPort);
        verify(storage, never()).store(any(), any(), any(), any(), any());
        verify(authorization).authorizeModule(ACTOR, MODULE);
        verify(authorization).requireScopeAvailable(CONTEXT);
        verify(authorization).requireElementInScope(CONTEXT, GROUP_ID);
        verify(authorization, never()).requireWrite(any());

        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditLogRecorder).record(audit.capture());
        AuditEvent event = audit.getValue();
        assertThat(event.actorId()).isEqualTo(1L);
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_ATTACHMENT_DOWNLOADED);
        assertThat(event.entityType()).isEqualTo(AuditEntityTypes.MAIL_ATTACHMENT);
        assertThat(event.entityId()).isEqualTo(ATTACHMENT_ID);
        assertThat(event.groupId()).isEqualTo(GROUP_ID);
        assertThat(event.previousValue()).isNull();
        assertThat(event.newValue()).containsEntry("status", "DOWNLOADED")
                .containsEntry("sizeBytes", 3L)
                .doesNotContainKeys("filename", "content", "localPath");
        assertThat(event.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void downloadForUserDownloadsFromGmailAndPersistsMetadata() {
        given(storage.store(ACCOUNT_ID, MESSAGE_ID, ATTACHMENT_ID, "invoice.pdf", ABC))
                .willReturn(LOCAL_PATH);
        given(mailboxGateway.downloadAttachment(ACCESS, "gmail-msg-1", "part-1"))
                .willReturn(new MailAttachment("invoice.pdf", "application/pdf", ABC));

        MailAttachmentContent content =
                service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID);

        assertThat(content.content()).isEqualTo(ABC);
        assertThat(content.sizeBytes()).isEqualTo(3L);
        ArgumentCaptor<MailAttachmentRecord> saved =
                ArgumentCaptor.forClass(MailAttachmentRecord.class);
        verify(attachmentRepository, atLeast(1)).saveAttachment(saved.capture());
        MailAttachmentRecord updated = saved.getAllValues().get(0);
        assertThat(updated.status()).isEqualTo(MailAttachmentStatus.DOWNLOADED);
        assertThat(updated.localPath()).isEqualTo(LOCAL_PATH);
        assertThat(updated.sha256()).isEqualTo(SHA_ABC);
        assertThat(updated.sizeBytes()).isEqualTo(3L);
        assertThat(updated.downloadedAt()).isEqualTo(NOW);
        assertThat(updated.errorReason()).isNull();
        verify(lock).close();
        verify(auditLogRecorder).record(any(AuditEvent.class));
    }

    @Test
    void downloadForUserRechecksLocalFileAfterAcquiringLock() {
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(notDownloaded()), Optional.of(downloaded()));
        given(storage.exists(LOCAL_PATH)).willReturn(true);
        given(storage.read(LOCAL_PATH)).willReturn(ABC);

        MailAttachmentContent content =
                service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID);

        assertThat(content.content()).isEqualTo(ABC);
        verifyNoInteractions(mailboxGateway, tokenProvider);
        verify(lock).close();
        verify(auditLogRecorder).record(any(AuditEvent.class));
    }

    @Test
    void downloadForUserNeedsRemoteWhenDownloadedFileIsMissing() {
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(downloaded()));
        given(storage.exists(LOCAL_PATH)).willReturn(false);
        given(storage.store(ACCOUNT_ID, MESSAGE_ID, ATTACHMENT_ID, "invoice.pdf", ABC))
                .willReturn(LOCAL_PATH);
        given(mailboxGateway.downloadAttachment(ACCESS, "gmail-msg-1", "part-1"))
                .willReturn(new MailAttachment("invoice.pdf", "application/pdf", ABC));

        MailAttachmentContent content =
                service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID);

        assertThat(content.content()).isEqualTo(ABC);
        verify(mailboxGateway).downloadAttachment(ACCESS, "gmail-msg-1", "part-1");
    }

    @Test
    void downloadForUserRejectsNotConnectedOnlyWhenRemoteIsNeeded() {
        given(accountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(account(MailAccountStatus.PENDING_AUTH)));

        assertThatThrownBy(() -> service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAccountNotAvailableException.class);
        verify(lockPort, never()).tryLockAttachment(anyLong());
        verifyNoInteractions(mailboxGateway, tokenProvider, auditLogRecorder);

        MailAttachmentRecord local = downloaded();
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(local));
        given(storage.exists(LOCAL_PATH)).willReturn(true);
        given(storage.read(LOCAL_PATH)).willReturn(ABC);

        assertThat(service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID).content())
                .isEqualTo(ABC);
    }

    @Test
    void downloadForUserMissingAttachmentOrMessageOrAccountIsNotFound() {
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.empty());
        assertThatThrownBy(() -> service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentNotFoundException.class);

        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(notDownloaded()));
        given(messageRepository.findById(MESSAGE_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentNotFoundException.class);

        given(messageRepository.findById(MESSAGE_ID)).willReturn(Optional.of(message()));
        given(accountRepository.findById(ACCOUNT_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentNotFoundException.class);
    }

    @Test
    void downloadForUserSizeLimitExceededMarksErrorWithoutStoring() {
        given(mailboxGateway.downloadAttachment(ACCESS, "gmail-msg-1", "part-1"))
                .willReturn(new MailAttachment("invoice.pdf", "application/pdf", ABC));
        MailAttachmentSettings tiny = new MailAttachmentSettings(
                2L, Duration.ofMillis(300), 30);

        assertThatThrownBy(() -> service(tiny).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentDownloadException.class);

        MailAttachmentRecord saved = savedError();
        assertThat(saved.errorReason())
                .isEqualTo(MailAttachmentErrorReasons.SIZE_LIMIT_EXCEEDED);
        assertThat(saved.localPath()).isNull();
        verify(storage, never()).store(any(), any(), any(), any(), any());
        verify(lock).close();
        verify(auditLogRecorder, never()).record(any());
    }

    @Test
    void downloadForUserMapsGmailAuthRejectedAndTokenUnavailable() {
        given(mailboxGateway.downloadAttachment(ACCESS, "gmail-msg-1", "part-1"))
                .willThrow(new GoogleAuthRejectedException("401"));

        assertThatThrownBy(() -> service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentDownloadException.class);
        assertThat(savedError().errorReason())
                .isEqualTo(MailAttachmentErrorReasons.GMAIL_AUTH_REJECTED);

        given(tokenProvider.provide(any(), any()))
                .willReturn(MailboxAccessTokenProvider.Result.failure(
                        MailboxAccessTokenProvider.Failure.TOKEN_UNAVAILABLE));

        assertThatThrownBy(() -> service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentDownloadException.class);
        verify(attachmentRepository, atLeast(2)).saveAttachment(any());
        verify(auditLogRecorder, never()).record(any());
    }

    @Test
    void downloadForUserStorageFailureMarksErrorAndDoesNotAudit() {
        given(mailboxGateway.downloadAttachment(ACCESS, "gmail-msg-1", "part-1"))
                .willReturn(new MailAttachment("invoice.pdf", "application/pdf", ABC));
        given(storage.store(ACCOUNT_ID, MESSAGE_ID, ATTACHMENT_ID, "invoice.pdf", ABC))
                .willThrow(new MailAttachmentDownloadException("disk full"));

        assertThatThrownBy(() -> service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentDownloadException.class);

        assertThat(savedError().errorReason())
                .isEqualTo(MailAttachmentErrorReasons.STORAGE_FAILED);
        verify(auditLogRecorder, never()).record(any());
        verify(lock).close();
    }

    @Test
    void downloadForUserTimeoutMarksErrorAndCancelsTask() throws InterruptedException {
        CountDownLatch entered = new CountDownLatch(1);
        given(mailboxGateway.downloadAttachment(anyString(), anyString(), anyString()))
                .willAnswer(invocation -> {
                    entered.countDown();
                    Thread.sleep(5_000);
                    return new MailAttachment("invoice.pdf", "application/pdf", ABC);
                });
        MailAttachmentSettings shortTimeout =
                new MailAttachmentSettings(1024L, Duration.ofMillis(80), 30);

        assertThatThrownBy(() -> service(shortTimeout).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentDownloadTimeoutException.class);

        assertThat(entered.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(savedError().errorReason())
                .isEqualTo(MailAttachmentErrorReasons.DOWNLOAD_TIMEOUT);
        verify(storage, never()).store(any(), any(), any(), any(), any());
        verify(lock).close();
        verify(auditLogRecorder, never()).record(any());
    }

    @Test
    void downloadForUserTimesOutWaitingForLock() {
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.empty());
        MailAttachmentSettings shortTimeout =
                new MailAttachmentSettings(1024L, Duration.ofMillis(50), 30);

        assertThatThrownBy(() -> service(shortTimeout).downloadForUser(ACTOR, ATTACHMENT_ID))
                .isInstanceOf(MailAttachmentDownloadTimeoutException.class);

        verify(lockPort, atLeast(2)).tryLockAttachment(ATTACHMENT_ID);
        verifyNoInteractions(mailboxGateway, tokenProvider, auditLogRecorder);
    }

    @Test
    void downloadForUserServesLocalFileIfOtherProcessCompletedWhileWaiting() {
        AtomicReference<MailAttachmentRecord> current =
                new AtomicReference<>(notDownloaded());
        AtomicBoolean firstAttempt = new AtomicBoolean(true);
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willAnswer(invocation -> Optional.of(current.get()));
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willAnswer(invocation -> {
            if (firstAttempt.compareAndSet(true, false)) {
                current.set(downloaded());
                return Optional.empty();
            }
            return Optional.of(lock);
        });
        given(storage.exists(LOCAL_PATH)).willReturn(true);
        given(storage.read(LOCAL_PATH)).willReturn(ABC);

        MailAttachmentContent content =
                service(settings()).downloadForUser(ACTOR, ATTACHMENT_ID);

        assertThat(content.content()).isEqualTo(ABC);
        verifyNoInteractions(mailboxGateway, tokenProvider);
        verify(lock, never()).close();
        verify(auditLogRecorder).record(any(AuditEvent.class));
    }

    @Test
    void downloadIfNeededSkipsWhenNothingCanBeDone() {
        MailAttachmentDownloadService service = service(settings());

        assertThat(service.downloadIfNeeded(null))
                .isEqualTo(MailAttachmentDownloadOutcome.SKIPPED);
        verifyNoInteractions(attachmentRepository);

        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.empty());
        assertThat(service.downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.SKIPPED);

        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(notDownloaded()));
        given(accountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(account(MailAccountStatus.ERROR)));
        assertThat(service.downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.SKIPPED);
        verify(lockPort, never()).tryLockAttachment(anyLong());

        given(accountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(account(MailAccountStatus.CONNECTED)));
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(downloaded()));
        given(storage.exists(LOCAL_PATH)).willReturn(true);
        given(storage.read(LOCAL_PATH)).willReturn(ABC);
        assertThat(service.downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.SKIPPED);
        verify(lockPort, never()).tryLockAttachment(anyLong());

        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(notDownloaded()));
        given(lockPort.tryLockAttachment(ATTACHMENT_ID)).willReturn(Optional.empty());
        assertThat(service.downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.SKIPPED);
        verifyNoInteractions(mailboxGateway, tokenProvider);
    }

    @Test
    void downloadIfNeededDownloadsWithoutAuditWhenLockIsAcquired() {
        given(storage.store(ACCOUNT_ID, MESSAGE_ID, ATTACHMENT_ID, "invoice.pdf", ABC))
                .willReturn(LOCAL_PATH);
        given(mailboxGateway.downloadAttachment(ACCESS, "gmail-msg-1", "part-1"))
                .willReturn(new MailAttachment("invoice.pdf", "application/pdf", ABC));

        MailAttachmentDownloadOutcome outcome =
                service(settings()).downloadIfNeeded(ATTACHMENT_ID);

        assertThat(outcome).isEqualTo(MailAttachmentDownloadOutcome.DOWNLOADED);
        ArgumentCaptor<MailAttachmentRecord> saved =
                ArgumentCaptor.forClass(MailAttachmentRecord.class);
        verify(attachmentRepository, atLeast(1)).saveAttachment(saved.capture());
        assertThat(saved.getAllValues().get(0).status())
                .isEqualTo(MailAttachmentStatus.DOWNLOADED);
        verify(lock).close();
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void downloadIfNeededRechecksLocalFileUnderLock() {
        given(attachmentRepository.findAttachmentById(ATTACHMENT_ID))
                .willReturn(Optional.of(notDownloaded()), Optional.of(downloaded()));
        given(storage.exists(LOCAL_PATH)).willReturn(true);
        given(storage.read(LOCAL_PATH)).willReturn(ABC);

        assertThat(service(settings()).downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.SKIPPED);
        verifyNoInteractions(mailboxGateway, tokenProvider, auditLogRecorder);
        verify(lock).close();
    }

    @Test
    void downloadIfNeededReturnsErrorAndMarksAttachmentOnFailures() {
        given(mailboxGateway.downloadAttachment(anyString(), anyString(), anyString()))
                .willThrow(new MailboxGatewayException("boom"));

        assertThat(service(settings()).downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.ERROR);
        assertThat(savedError().errorReason())
                .isEqualTo(MailAttachmentErrorReasons.GMAIL_DOWNLOAD_FAILED);
        verify(lock).close();
        verifyNoInteractions(auditLogRecorder);
    }

    @Test
    void downloadIfNeededTimeoutReturnsError() throws InterruptedException {
        given(mailboxGateway.downloadAttachment(anyString(), anyString(), anyString()))
                .willAnswer(invocation -> {
                    Thread.sleep(5_000);
                    return new MailAttachment("invoice.pdf", "application/pdf", ABC);
                });
        MailAttachmentSettings shortTimeout =
                new MailAttachmentSettings(1024L, Duration.ofMillis(80), 30);

        assertThat(service(shortTimeout).downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.ERROR);
        assertThat(savedError().errorReason())
                .isEqualTo(MailAttachmentErrorReasons.DOWNLOAD_TIMEOUT);
        verify(lock).close();
    }

    @Test
    void downloadIfNeededExecutorRejectionMarksCancelledError() {
        Executor rejecting = command -> {
            throw new RejectedExecutionException("queue full");
        };
        MailAttachmentDownloadService service = new MailAttachmentDownloadService(
                attachmentRepository,
                accountRepository,
                messageRepository,
                mailboxGateway,
                tokenProvider,
                storage,
                lockPort,
                settings(),
                authorization,
                auditLogRecorder,
                rejecting,
                CLOCK,
                5L);

        assertThat(service.downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.ERROR);
        assertThat(savedError().errorReason())
                .isEqualTo(MailAttachmentErrorReasons.DOWNLOAD_CANCELLED);
        verify(lock).close();
    }

    @Test
    void errorPersistenceFailureDoesNotPreventErrorOutcome() {
        given(mailboxGateway.downloadAttachment(anyString(), anyString(), anyString()))
                .willThrow(new MailboxGatewayException("boom"));
        given(attachmentRepository.saveAttachment(any()))
                .willThrow(new IllegalStateException("db down"));

        assertThat(service(settings()).downloadIfNeeded(ATTACHMENT_ID))
                .isEqualTo(MailAttachmentDownloadOutcome.ERROR);
        verify(attachmentRepository, times(1)).saveAttachment(any());
    }

    @Test
    void validatesConstructorArguments() {
        MailAttachmentSettings settings = settings();
        assertThatThrownBy(() -> new MailAttachmentDownloadService(
                null, accountRepository, messageRepository, mailboxGateway, tokenProvider,
                storage, lockPort, settings, authorization, auditLogRecorder, executor, CLOCK))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailAttachmentDownloadService(
                attachmentRepository, accountRepository, messageRepository, mailboxGateway,
                tokenProvider, storage, lockPort, settings, authorization, auditLogRecorder,
                executor, CLOCK, 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private MailAttachmentDownloadService service(MailAttachmentSettings settings) {
        return new MailAttachmentDownloadService(
                attachmentRepository,
                accountRepository,
                messageRepository,
                mailboxGateway,
                tokenProvider,
                storage,
                lockPort,
                settings,
                authorization,
                auditLogRecorder,
                executor,
                CLOCK,
                5L);
    }

    private MailAttachmentRecord savedError() {
        ArgumentCaptor<MailAttachmentRecord> saved =
                ArgumentCaptor.forClass(MailAttachmentRecord.class);
        verify(attachmentRepository, atLeast(1)).saveAttachment(saved.capture());
        return saved.getAllValues().stream()
                .filter(record -> record.status() == MailAttachmentStatus.ERROR)
                .reduce((first, second) -> second)
                .orElseThrow();
    }

    private static MailAttachmentSettings settings() {
        return new MailAttachmentSettings(1024L, Duration.ofMillis(300), 30);
    }

    private static MailAttachmentRecord notDownloaded() {
        return new MailAttachmentRecord(
                ATTACHMENT_ID, MESSAGE_ID, "part-1", "gmail-att-1", "invoice.pdf",
                "application/pdf", 10L, null, null, MailAttachmentStatus.NOT_DOWNLOADED,
                null, null);
    }

    private static MailAttachmentRecord downloaded() {
        return new MailAttachmentRecord(
                ATTACHMENT_ID, MESSAGE_ID, "part-1", "gmail-att-1", "invoice.pdf",
                "application/pdf", 3L, SHA_ABC, LOCAL_PATH, MailAttachmentStatus.DOWNLOADED,
                NOW.minusSeconds(60), null);
    }

    private static MailMessageRecord message() {
        return new MailMessageRecord(
                MESSAGE_ID, ACCOUNT_ID, "gmail-msg-1", "thread-1", "sender@example.com",
                List.of("recipient@example.com"), "Subject", NOW, NOW, true, "snippet");
    }

    private static MailAccount account(MailAccountStatus status) {
        return new MailAccount(
                ACCOUNT_ID, "Mail", "user@example.com", null, GROUP_ID, status, "encrypted",
                NOW.minusSeconds(100), null, null, NOW.minusSeconds(200), 1);
    }

    private static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }
}
