package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.GoogleOAuthException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountErrorReasons;
import com.apphouse.mailbox.domain.model.MailAccountInvalidStateException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessage;
import com.apphouse.mailbox.domain.model.MailMessagePart;
import com.apphouse.mailbox.domain.model.MailMessageQuery;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.MailMessageSummary;
import com.apphouse.mailbox.domain.model.MailSyncInProgressException;
import com.apphouse.mailbox.domain.model.MailSyncResult;
import com.apphouse.mailbox.domain.model.MailSyncState;
import com.apphouse.mailbox.domain.model.MailSyncStateView;
import com.apphouse.mailbox.domain.model.MailboxGatewayException;
import com.apphouse.mailbox.domain.model.MailboxMessagePage;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.model.TokenCipherException;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailSyncAsyncExecutor;
import com.apphouse.mailbox.domain.port.out.MailSyncLock;
import com.apphouse.mailbox.domain.port.out.MailSyncLockPort;
import com.apphouse.mailbox.domain.port.out.MailSyncStateRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

class MailSyncServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Instant WATERMARK = Instant.parse("2026-12-24T12:00:00Z");
    private static final Instant START_DATE = Instant.parse("2026-12-20T00:00:00Z");
    private static final String ACTOR = "admin@example.com";
    private static final String MODULE = DeclaredModule.MAILBOX.code();
    private static final long ACCOUNT_ID = 7L;
    private static final long GROUP_ID = 3L;
    private static final String ENCRYPTED = "encrypted-refresh";
    private static final String REFRESH = "refresh-token";
    private static final String ACCESS = "access-token";
    private static final AuthorizationContext CONTEXT = new AuthorizationContext(
            new User(1L, ACTOR, "Admin", "User", UserStatus.APPROVED, GROUP_ID, NOW, NOW, null),
            ModuleRole.ADMIN,
            ScopeType.GROUP_SUBTREE,
            new AccessScope(Set.of(GROUP_ID), false));

    private final MailAccountRepository mailAccountRepository = mock(MailAccountRepository.class);
    private final MailMessageRepository mailMessageRepository = mock(MailMessageRepository.class);
    private final MailSyncStateRepository mailSyncStateRepository =
            mock(MailSyncStateRepository.class);
    private final MailSyncLockPort mailSyncLockPort = mock(MailSyncLockPort.class);
    private final TokenCipher tokenCipher = mock(TokenCipher.class);
    private final GoogleOAuthPort googleOAuthPort = mock(GoogleOAuthPort.class);
    private final MailboxGateway mailboxGateway = mock(MailboxGateway.class);
    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final RecordingExecutor executor = new RecordingExecutor();
    private final Map<Long, FakeLock> locks = new HashMap<>();

    private MailSyncService service;

    @BeforeEach
    void setUp() {
        given(authorization.authorizeModule(ACTOR, MODULE)).willReturn(CONTEXT);
        given(mailAccountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(connectedAccount()));
        given(mailAccountRepository.findByStatus(MailAccountStatus.CONNECTED))
                .willReturn(List.of(connectedAccount()));
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.empty());
        given(mailSyncStateRepository.save(any(MailSyncState.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(mailSyncLockPort.tryLock(anyLong())).willAnswer(invocation -> {
            Long accountId = invocation.getArgument(0);
            FakeLock lock = new FakeLock();
            locks.put(accountId, lock);
            return Optional.of(lock);
        });
        given(mailSyncLockPort.isLocked(ACCOUNT_ID)).willReturn(false);
        given(tokenCipher.decrypt(ENCRYPTED)).willReturn(REFRESH);
        given(googleOAuthPort.refreshAccessToken(REFRESH))
                .willReturn(new OAuthTokens(ACCESS, null, "scope"));
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(), null));
        given(mailMessageRepository.existsByAccountIdAndGmailMessageId(anyLong(), anyString()))
                .willReturn(false);
        given(mailMessageRepository.saveMessageWithAttachments(
                        any(MailMessageRecord.class), anyList()))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(mailMessageRepository.findReconciliationCandidates(
                        anyLong(), any(), anyInt()))
                .willReturn(List.of());
        service = createService(executor, null);
    }

    @Test
    void firstSyncWithoutStartDateRequestsAllMessagesAndSavesAttachments() {
        MailMessagePart attachmentPart = new MailMessagePart(
                "1.2", "application/pdf", "doc.pdf", 42L, "att-1", null);
        MailMessagePart attachmentWithoutPartId = new MailMessagePart(
                null, "text/plain", "orphan.txt", 1L, "att-2", null);
        MailMessagePart inlinePart = new MailMessagePart(
                "1.1", "text/plain", null, 0L, null, null);
        MailMessageSummary summary = new MailMessageSummary(
                "m1", "t1", "Secret subject", "secret-sender@example.com",
                List.of("to@example.com"), NOW.minusSeconds(100), "secret snippet", true,
                List.of(new MailMessagePart(
                        "1", "multipart/mixed", null, 0L, null,
                        List.of(attachmentPart, attachmentWithoutPartId, inlinePart))));
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(summary), null));

        int processed = service.syncConnectedAccounts();

        assertThat(processed).isEqualTo(1);
        ArgumentCaptor<MailMessageQuery> query =
                ArgumentCaptor.forClass(MailMessageQuery.class);
        verify(mailboxGateway).listMessages(eq(ACCESS), query.capture());
        assertThat(query.getValue().search()).isNull();
        assertThat(query.getValue().maxResults()).isEqualTo(500);
        assertThat(query.getValue().pageToken()).isNull();

        ArgumentCaptor<MailMessageRecord> message =
                ArgumentCaptor.forClass(MailMessageRecord.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MailAttachmentRecord>> attachments =
                ArgumentCaptor.forClass(List.class);
        verify(mailMessageRepository).saveMessageWithAttachments(
                message.capture(), attachments.capture());
        MailMessageRecord saved = message.getValue();
        assertThat(saved.accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(saved.gmailMessageId()).isEqualTo("m1");
        assertThat(saved.threadId()).isEqualTo("t1");
        assertThat(saved.sender()).isEqualTo("secret-sender@example.com");
        assertThat(saved.recipients()).containsExactly("to@example.com");
        assertThat(saved.subject()).isEqualTo("Secret subject");
        assertThat(saved.receivedAt()).isEqualTo(NOW.minusSeconds(100));
        assertThat(saved.readAt()).isEqualTo(NOW);
        assertThat(saved.hasAttachments()).isTrue();
        assertThat(saved.snippet()).isEqualTo("secret snippet");
        assertThat(attachments.getValue()).hasSize(1);
        MailAttachmentRecord attachment = attachments.getValue().get(0);
        assertThat(attachment.partId()).isEqualTo("1.2");
        assertThat(attachment.gmailAttachmentId()).isEqualTo("att-1");
        assertThat(attachment.filename()).isEqualTo("doc.pdf");
        assertThat(attachment.mimeType()).isEqualTo("application/pdf");
        assertThat(attachment.sizeBytes()).isEqualTo(42L);
        assertThat(attachment.status()).isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        assertThat(attachment.sha256()).isNull();
        assertThat(attachment.localPath()).isNull();
        assertThat(attachment.downloadedAt()).isNull();

        MailSyncState state = capturedState();
        assertThat(state.accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(state.watermark()).isEqualTo(NOW.minusSeconds(100));
        assertThat(state.lastSyncAt()).isEqualTo(NOW);
        assertThat(state.result()).isEqualTo(MailSyncResult.SUCCESS);
        assertThat(state.newMessagesCount()).isEqualTo(1);
        assertThat(state.attachmentsReconciledAt()).isEqualTo(NOW);
        assertThat(locks.get(ACCOUNT_ID).isClosed()).isTrue();
        verify(mailAccountRepository, never()).save(any());
        verify(mailMessageRepository).findReconciliationCandidates(ACCOUNT_ID, null, 100);
        verify(mailboxGateway, never()).getMessage(anyString(), anyString());
    }

    @Test
    void firstSyncWithStartDateFiltersEarlierMessagesAndRequestsAfterEpochSeconds() {
        MailMessageSummary before = summary("before", START_DATE.minusSeconds(1));
        MailMessageSummary atStart = summary("at-start", START_DATE);
        MailMessageSummary after = summary("after", START_DATE.plusSeconds(30));
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(after, before, atStart), null));
        MailSyncService withStartDate = createService(executor, START_DATE);

        withStartDate.syncConnectedAccounts();

        ArgumentCaptor<MailMessageQuery> query =
                ArgumentCaptor.forClass(MailMessageQuery.class);
        verify(mailboxGateway).listMessages(eq(ACCESS), query.capture());
        assertThat(query.getValue().search())
                .isEqualTo("after:" + START_DATE.getEpochSecond());
        ArgumentCaptor<MailMessageRecord> saved =
                ArgumentCaptor.forClass(MailMessageRecord.class);
        verify(mailMessageRepository, times(2))
                .saveMessageWithAttachments(saved.capture(), anyList());
        assertThat(saved.getAllValues())
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("at-start", "after");
        MailSyncState state = capturedState();
        assertThat(state.result()).isEqualTo(MailSyncResult.SUCCESS);
        assertThat(state.newMessagesCount()).isEqualTo(2);
        assertThat(state.watermark()).isEqualTo(after.receivedAt());
    }

    @Test
    void incrementalSyncUsesWatermarkAndIgnoresMessagesNotNewer() {
        MailMessageSummary before = summary("before", WATERMARK.minusSeconds(1));
        MailMessageSummary equal = summary("equal", WATERMARK);
        MailMessageSummary after = summary("after", WATERMARK.plusSeconds(5));
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(600),
                        MailSyncResult.SUCCESS, 1)));
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(equal, before, after), null));

        service.syncConnectedAccounts();

        ArgumentCaptor<MailMessageQuery> query =
                ArgumentCaptor.forClass(MailMessageQuery.class);
        verify(mailboxGateway).listMessages(eq(ACCESS), query.capture());
        assertThat(query.getValue().search())
                .isEqualTo("after:" + WATERMARK.getEpochSecond());
        ArgumentCaptor<MailMessageRecord> saved =
                ArgumentCaptor.forClass(MailMessageRecord.class);
        verify(mailMessageRepository).saveMessageWithAttachments(saved.capture(), anyList());
        assertThat(saved.getValue().gmailMessageId()).isEqualTo("after");
        MailSyncState state = capturedState();
        assertThat(state.result()).isEqualTo(MailSyncResult.SUCCESS);
        assertThat(state.newMessagesCount()).isEqualTo(1);
        assertThat(state.watermark()).isEqualTo(after.receivedAt());
    }

    @Test
    void paginationFollowsNextTokenAndStopsOnRepeatedOrMissingToken() {
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(
                        new MailboxMessagePage(List.of(summary("m1", NOW.minusSeconds(30))),
                                "p1"),
                        new MailboxMessagePage(List.of(summary("m2", NOW.minusSeconds(20))),
                                "p2"),
                        new MailboxMessagePage(List.of(summary("m3", NOW.minusSeconds(10))),
                                "p2"));

        service.syncConnectedAccounts();

        ArgumentCaptor<MailMessageQuery> queries =
                ArgumentCaptor.forClass(MailMessageQuery.class);
        verify(mailboxGateway, times(3)).listMessages(eq(ACCESS), queries.capture());
        assertThat(queries.getAllValues())
                .extracting(MailMessageQuery::pageToken)
                .containsExactly(null, "p1", "p2");
        verify(mailMessageRepository, times(3))
                .saveMessageWithAttachments(any(MailMessageRecord.class), anyList());
        assertThat(capturedState().newMessagesCount()).isEqualTo(3);
    }

    @Test
    void nullPageOrNullMessagesAreHandledAsEmptyResult() {
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(null);

        service.syncConnectedAccounts();

        assertThat(capturedState().result()).isEqualTo(MailSyncResult.SUCCESS);
        assertThat(capturedState().newMessagesCount()).isZero();

        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(null, " "));
        service.syncConnectedAccounts();
        verify(mailMessageRepository, never())
                .saveMessageWithAttachments(any(MailMessageRecord.class), anyList());
    }

    @Test
    void idempotentRerunSkipsExistingMessagesAndKeepsWatermarkWhenNoNewOnes() {
        MailMessageSummary existing = summary("m1", NOW.minusSeconds(10));
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(600),
                        MailSyncResult.SUCCESS, 1)));
        given(mailMessageRepository.existsByAccountIdAndGmailMessageId(ACCOUNT_ID, "m1"))
                .willReturn(true);
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(existing), null));

        service.syncConnectedAccounts();

        verify(mailMessageRepository, never())
                .saveMessageWithAttachments(any(MailMessageRecord.class), anyList());
        MailSyncState state = capturedState();
        assertThat(state.result()).isEqualTo(MailSyncResult.SUCCESS);
        assertThat(state.newMessagesCount()).isZero();
        assertThat(state.watermark()).isEqualTo(WATERMARK);
    }

    @Test
    void partialFailureDoesNotStopOthersAndFreezesWatermarkUntilGap() {
        MailMessageSummary a = summary("m-a", NOW.minusSeconds(300));
        MailMessageSummary b = summary("m-b", NOW.minusSeconds(200));
        MailMessageSummary c = summary("m-c", NOW.minusSeconds(100));
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(c, a, b), null));
        given(mailMessageRepository.saveMessageWithAttachments(
                        any(MailMessageRecord.class), anyList()))
                .willAnswer(invocation -> {
                    MailMessageRecord message = invocation.getArgument(0);
                    if ("m-b".equals(message.gmailMessageId())) {
                        throw new IllegalStateException("db failure");
                    }
                    return message;
                });

        service.syncConnectedAccounts();

        MailSyncState state = capturedState();
        assertThat(state.result()).isEqualTo(MailSyncResult.PARTIAL);
        assertThat(state.newMessagesCount()).isEqualTo(2);
        assertThat(state.watermark()).isEqualTo(a.receivedAt());
        verify(mailMessageRepository, times(3))
                .saveMessageWithAttachments(any(MailMessageRecord.class), anyList());
        verify(mailAccountRepository, never()).save(any());
    }

    @Test
    void invalidMessageSummaryCountsAsPartialFailureWithLogRedaction() {
        MailMessageSummary invalid = new MailMessageSummary(
                "bad-id", null, "Secret subject", "secret-sender@example.com",
                List.of("secret-recipient@example.com"), null, "secret snippet", false,
                List.of());
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(invalid), null));
        Logger logger = (Logger) LoggerFactory.getLogger(MailSyncService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.syncConnectedAccounts();
        } finally {
            logger.detachAppender(appender);
        }

        MailSyncState state = capturedState();
        assertThat(state.result()).isEqualTo(MailSyncResult.PARTIAL);
        assertThat(state.newMessagesCount()).isZero();
        assertThat(state.watermark()).isNull();
        String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (left, right) -> left + "\n" + right);
        assertThat(logs)
                .contains("accountId=7")
                .contains("gmailMessageId=bad-id")
                .contains("IllegalArgumentException")
                .doesNotContain("Secret subject")
                .doesNotContain("secret-sender@example.com")
                .doesNotContain("secret snippet")
                .doesNotContain("secret-recipient@example.com");
    }

    @Test
    void decryptFailureAndMissingTokenRecordFailedStateWithoutTouchingAccount() {
        given(tokenCipher.decrypt(ENCRYPTED))
                .willThrow(new TokenCipherException("decrypt failed"));
        Logger logger = (Logger) LoggerFactory.getLogger(MailSyncService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.syncConnectedAccounts();
        } finally {
            logger.detachAppender(appender);
        }

        MailSyncState state = capturedState();
        assertThat(state.result()).isEqualTo(MailSyncResult.FAILED);
        assertThat(state.newMessagesCount()).isZero();
        assertThat(state.lastSyncAt()).isEqualTo(NOW);
        assertThat(state.watermark()).isNull();
        verify(mailboxGateway, never()).listMessages(anyString(), any());
        verify(mailAccountRepository, never()).save(any());
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("token-unavailable")
                        && !message.contains(ENCRYPTED)
                        && !message.contains(REFRESH));

        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.of(
                new MailAccount(ACCOUNT_ID, "Mail", "user@example.com", null, GROUP_ID,
                        MailAccountStatus.CONNECTED, null, NOW.minusSeconds(100),
                        null, null, NOW.minusSeconds(200), 1)));
        service.syncConnectedAccounts();
        verify(tokenCipher, times(1)).decrypt(any());
    }

    @Test
    void tokenRefreshRejectionsMarkAccountErrorAndOtherErrorsKeepAccount() {
        MailAccount account = connectedAccount();
        given(googleOAuthPort.refreshAccessToken(REFRESH))
                .willThrow(new GoogleAuthRejectedException("invalid_grant"));
        Logger logger = (Logger) LoggerFactory.getLogger(MailSyncService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.syncConnectedAccounts();
        } finally {
            logger.detachAppender(appender);
        }

        ArgumentCaptor<MailAccount> savedAccount = ArgumentCaptor.forClass(MailAccount.class);
        verify(mailAccountRepository).save(savedAccount.capture());
        assertThat(savedAccount.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
        assertThat(savedAccount.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED);
        assertThat(savedAccount.getValue().lastErrorAt()).isEqualTo(NOW);
        assertThat(capturedState().result()).isEqualTo(MailSyncResult.FAILED);
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("auth-rejected")
                        && !message.contains("user@example.com")
                        && !message.contains(REFRESH)
                        && !message.contains(ACCESS));

        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.of(account));
        org.mockito.Mockito.doThrow(new GoogleOAuthException("network down"))
                .when(googleOAuthPort).refreshAccessToken(REFRESH);
        service.syncConnectedAccounts();
        verify(mailAccountRepository, times(1)).save(any());
        assertThat(capturedState().result()).isEqualTo(MailSyncResult.FAILED);

        org.mockito.Mockito.doReturn(new OAuthTokens(" ", null, "scope"))
                .when(googleOAuthPort).refreshAccessToken(REFRESH);
        service.syncConnectedAccounts();
        verify(mailAccountRepository, times(1)).save(any());
        assertThat(capturedState().result()).isEqualTo(MailSyncResult.FAILED);
    }

    @Test
    void listingAuthRejectionMarksErrorAndOtherListingErrorsKeepAccount() {
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willThrow(new GoogleAuthRejectedException("401"));
        service.syncConnectedAccounts();

        ArgumentCaptor<MailAccount> savedAccount = ArgumentCaptor.forClass(MailAccount.class);
        verify(mailAccountRepository).save(savedAccount.capture());
        assertThat(savedAccount.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
        assertThat(savedAccount.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED);
        assertThat(capturedState().result()).isEqualTo(MailSyncResult.FAILED);

        given(mailAccountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(connectedAccount()));
        org.mockito.Mockito.doThrow(new MailboxGatewayException("boom"))
                .when(mailboxGateway).listMessages(eq(ACCESS), any(MailMessageQuery.class));
        service.syncConnectedAccounts();
        verify(mailAccountRepository, times(1)).save(any());
        assertThat(capturedState().result()).isEqualTo(MailSyncResult.FAILED);
    }

    @Test
    void scheduledSyncSkipsLockedAccountsAndIsolatesAccountFailures() {
        MailAccount first = connectedAccount(7L);
        MailAccount second = connectedAccount(8L);
        given(mailAccountRepository.findByStatus(MailAccountStatus.CONNECTED))
                .willReturn(List.of(first, second));
        given(mailAccountRepository.findById(7L)).willReturn(Optional.of(first));
        given(mailAccountRepository.findById(8L)).willReturn(Optional.of(second));
        given(mailSyncStateRepository.findByAccountId(7L)).willReturn(Optional.empty());
        given(mailSyncStateRepository.findByAccountId(8L)).willReturn(Optional.empty());
        given(mailSyncStateRepository.save(any(MailSyncState.class)))
                .willAnswer(invocation -> {
                    MailSyncState state = invocation.getArgument(0);
                    if (Long.valueOf(7L).equals(state.accountId())) {
                        throw new IllegalStateException("save state failure");
                    }
                    return state;
                });

        int processed = service.syncConnectedAccounts();

        assertThat(processed).isEqualTo(1);
        assertThat(locks.get(7L).isClosed()).isTrue();
        assertThat(locks.get(8L).isClosed()).isTrue();
        verify(mailboxGateway, times(2)).listMessages(eq(ACCESS), any(MailMessageQuery.class));
    }

    @Test
    void scheduledSyncSkipsWhenLockCannotBeAcquired() {
        given(mailSyncLockPort.tryLock(ACCOUNT_ID)).willReturn(Optional.empty());

        int processed = service.syncConnectedAccounts();

        assertThat(processed).isZero();
        verifyNoInteractions(mailboxGateway, tokenCipher, googleOAuthPort);
    }

    @Test
    void manualSyncDispatchesAsyncAndReleasesLockAfterTask() {
        service.triggerManualSync(ACTOR, ACCOUNT_ID);

        verify(authorization).authorizeModule(ACTOR, MODULE);
        verify(authorization).requireElementInScope(CONTEXT, GROUP_ID);
        verify(authorization).requireWrite(CONTEXT);
        assertThat(executor.tasks).hasSize(1);
        FakeLock lock = locks.get(ACCOUNT_ID);
        assertThat(lock.isClosed()).isFalse();
        verify(mailboxGateway, never()).listMessages(anyString(), any());

        executor.runAll();

        assertThat(lock.isClosed()).isTrue();
        verify(mailboxGateway).listMessages(eq(ACCESS), any(MailMessageQuery.class));
        verify(mailSyncStateRepository).save(any(MailSyncState.class));
    }

    @Test
    void manualSyncReleasesLockWhenDispatchFails() {
        FakeLock lock = new FakeLock();
        locks.put(ACCOUNT_ID, lock);
        given(mailSyncLockPort.tryLock(ACCOUNT_ID)).willReturn(Optional.of(lock));
        MailSyncService failingService = createService(task -> {
            throw new IllegalStateException("executor rejected");
        }, null);

        assertThatThrownBy(() -> failingService.triggerManualSync(ACTOR, ACCOUNT_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("executor rejected");
        assertThat(lock.isClosed()).isTrue();
    }

    @Test
    void manualSyncRejectsNonConnectedAccountAndLockHeld() {
        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.of(
                new MailAccount(ACCOUNT_ID, "Mail", "user@example.com", null, GROUP_ID,
                        MailAccountStatus.PENDING_AUTH, null, null, null, null,
                        NOW.minusSeconds(100), 0)));

        assertThatThrownBy(() -> service.triggerManualSync(ACTOR, ACCOUNT_ID))
                .isInstanceOf(MailAccountInvalidStateException.class);
        verify(mailSyncLockPort, never()).tryLock(anyLong());
        assertThat(executor.tasks).isEmpty();

        given(mailAccountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(connectedAccount()));
        given(mailSyncLockPort.tryLock(ACCOUNT_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.triggerManualSync(ACTOR, ACCOUNT_ID))
                .isInstanceOf(MailSyncInProgressException.class);
        assertThat(executor.tasks).isEmpty();
    }

    @Test
    void manualSyncEnforcesAuthorizationPrecedenceAndMissingAccount() {
        given(authorization.authorizeModule(ACTOR, MODULE))
                .willThrow(new AuthenticationRequiredException("no session"));
        assertThatThrownBy(() -> service.triggerManualSync(ACTOR, ACCOUNT_ID))
                .isInstanceOf(AuthenticationRequiredException.class);
        verify(mailAccountRepository, never()).findById(anyLong());

        org.mockito.BDDMockito.willReturn(CONTEXT)
                .given(authorization).authorizeModule(ACTOR, MODULE);
        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.triggerManualSync(ACTOR, ACCOUNT_ID))
                .isInstanceOf(MailAccountNotFoundException.class);
        verify(authorization, never()).requireElementInScope(any(), any());

        given(mailAccountRepository.findById(ACCOUNT_ID))
                .willReturn(Optional.of(connectedAccount()));
        org.mockito.Mockito.doThrow(new ScopeViolationException("out of scope"))
                .when(authorization).requireElementInScope(CONTEXT, GROUP_ID);
        assertThatThrownBy(() -> service.triggerManualSync(ACTOR, ACCOUNT_ID))
                .isInstanceOf(ScopeViolationException.class);
        verify(authorization, never()).requireWrite(any());

        org.mockito.Mockito.doNothing().when(authorization)
                .requireElementInScope(CONTEXT, GROUP_ID);
        org.mockito.Mockito.doThrow(new WriteOperationForbiddenException("reader"))
                .when(authorization).requireWrite(CONTEXT);
        assertThatThrownBy(() -> service.triggerManualSync(ACTOR, ACCOUNT_ID))
                .isInstanceOf(WriteOperationForbiddenException.class);
        verify(mailSyncLockPort, never()).tryLock(anyLong());
    }

    @Test
    void getSyncStateReturnsStoredOrNeverSyncedWithInProgress() {
        given(mailSyncLockPort.isLocked(ACCOUNT_ID)).willReturn(true);

        MailSyncStateView never = service.getSyncState(ACTOR, ACCOUNT_ID);

        assertThat(never.accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(never.watermark()).isNull();
        assertThat(never.lastSyncAt()).isNull();
        assertThat(never.result()).isNull();
        assertThat(never.newMessagesCount()).isZero();
        assertThat(never.inProgress()).isTrue();
        verify(authorization).requireElementInScope(CONTEXT, GROUP_ID);

        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(60),
                        MailSyncResult.PARTIAL, 4)));
        given(mailSyncLockPort.isLocked(ACCOUNT_ID)).willReturn(false);

        MailSyncStateView stored = service.getSyncState(ACTOR, ACCOUNT_ID);

        assertThat(stored.watermark()).isEqualTo(WATERMARK);
        assertThat(stored.lastSyncAt()).isEqualTo(NOW.minusSeconds(60));
        assertThat(stored.result()).isEqualTo(MailSyncResult.PARTIAL);
        assertThat(stored.newMessagesCount()).isEqualTo(4);
        assertThat(stored.inProgress()).isFalse();

        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.getSyncState(ACTOR, ACCOUNT_ID))
                .isInstanceOf(MailAccountNotFoundException.class);
    }

    @Test
    void newMessageHasAttachmentsIsDerivedFromExtractedPartsNotPayloadFlag() {
        MailMessageSummary flaggedTrueNoParts = new MailMessageSummary(
                "m-flag", "t1", "Subject", "sender@example.com",
                List.of("to@example.com"), NOW.minusSeconds(20), "snippet", true,
                List.of());
        MailMessageSummary flaggedFalseWithRoot = new MailMessageSummary(
                "m-root", "t2", "Subject", "sender@example.com",
                List.of("to@example.com"), NOW.minusSeconds(10), "snippet", false,
                List.of(new MailMessagePart(
                        "root", "application/pdf", "root.pdf", 5L, "att-root", null)));
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(
                        List.of(flaggedTrueNoParts, flaggedFalseWithRoot), null));

        service.syncConnectedAccounts();

        ArgumentCaptor<MailMessageRecord> records =
                ArgumentCaptor.forClass(MailMessageRecord.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MailAttachmentRecord>> attachments =
                ArgumentCaptor.forClass(List.class);
        verify(mailMessageRepository, times(2))
                .saveMessageWithAttachments(records.capture(), attachments.capture());
        assertThat(records.getAllValues())
                .extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("m-flag", "m-root");
        assertThat(records.getAllValues().get(0).hasAttachments()).isFalse();
        assertThat(attachments.getAllValues().get(0)).isEmpty();
        assertThat(records.getAllValues().get(1).hasAttachments()).isTrue();
        assertThat(attachments.getAllValues().get(1))
                .extracting(MailAttachmentRecord::partId)
                .containsExactly("root");
    }

    @Test
    void reconciliationExtractsAttachmentsUpdatesCandidatesAndMarksState() {
        MailMessageRecord candidate = reconciliationCandidate(10L, "old-1");
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(600),
                        MailSyncResult.SUCCESS, 1)));
        given(mailMessageRepository.findReconciliationCandidates(ACCOUNT_ID, null, 100))
                .willReturn(List.of(candidate));
        given(mailboxGateway.getMessage(ACCESS, "old-1"))
                .willReturn(gatewayMessage("old-1", List.of(new MailMessagePart(
                        "root", "application/pdf", "secret-file.pdf", 10L, "att-root", null))));

        service.syncConnectedAccounts();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MailAttachmentRecord>> attachments =
                ArgumentCaptor.forClass(List.class);
        verify(mailMessageRepository).reconcileMessageAttachments(
                eq(10L), eq(true), attachments.capture());
        assertThat(attachments.getValue()).hasSize(1);
        MailAttachmentRecord attachment = attachments.getValue().get(0);
        assertThat(attachment.partId()).isEqualTo("root");
        assertThat(attachment.filename()).isEqualTo("secret-file.pdf");
        assertThat(attachment.gmailAttachmentId()).isEqualTo("att-root");
        assertThat(attachment.status()).isEqualTo(MailAttachmentStatus.NOT_DOWNLOADED);
        verify(mailMessageRepository, never())
                .saveMessageWithAttachments(any(MailMessageRecord.class), anyList());
        MailSyncState state = capturedState();
        assertThat(state.attachmentsReconciledAt()).isEqualTo(NOW);
        assertThat(state.watermark()).isEqualTo(WATERMARK);
        assertThat(state.result()).isEqualTo(MailSyncResult.SUCCESS);
        assertThat(state.newMessagesCount()).isZero();
    }

    @Test
    void reconciliationIsSkippedAndMarkPreservedWhenMarkAlreadyPresent() {
        Instant previousMark = NOW.minusSeconds(3600);
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(600),
                        MailSyncResult.SUCCESS, 1, previousMark)));

        service.syncConnectedAccounts();

        verify(mailMessageRepository, never())
                .findReconciliationCandidates(anyLong(), any(), anyInt());
        verify(mailboxGateway, never()).getMessage(anyString(), anyString());
        MailSyncState state = capturedState();
        assertThat(state.attachmentsReconciledAt()).isEqualTo(previousMark);
        assertThat(state.watermark()).isEqualTo(WATERMARK);
        assertThat(state.result()).isEqualTo(MailSyncResult.SUCCESS);
    }

    @Test
    void reconciliationFailureIsIsolatedLeavesMarkNullAndRetriesNextSync() {
        MailMessageRecord failing = reconciliationCandidate(1L, "old-fail");
        MailMessageRecord good = reconciliationCandidate(2L, "old-good");
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(600),
                        MailSyncResult.SUCCESS, 1)));
        given(mailMessageRepository.findReconciliationCandidates(ACCOUNT_ID, null, 100))
                .willReturn(List.of(failing, good));
        given(mailboxGateway.getMessage(ACCESS, "old-fail"))
                .willThrow(new IllegalStateException("secret-failure-detail"));
        given(mailboxGateway.getMessage(ACCESS, "old-good"))
                .willReturn(gatewayMessage("old-good", List.of(new MailMessagePart(
                        "root", "application/pdf", "secret-file.pdf", 10L, "att-root", null))));
        Logger logger = (Logger) LoggerFactory.getLogger(MailSyncService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.syncConnectedAccounts();
        } finally {
            logger.detachAppender(appender);
        }

        verify(mailMessageRepository, never())
                .reconcileMessageAttachments(eq(1L), anyBoolean(), anyList());
        verify(mailMessageRepository).reconcileMessageAttachments(
                eq(2L), eq(true), anyList());
        MailSyncState state = capturedState();
        assertThat(state.attachmentsReconciledAt()).isNull();
        assertThat(state.watermark()).isEqualTo(WATERMARK);
        assertThat(state.result()).isEqualTo(MailSyncResult.SUCCESS);
        String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (left, right) -> left + "\n" + right);
        assertThat(logs)
                .contains("accountId=7")
                .contains("gmailMessageId=old-fail")
                .contains("IllegalStateException")
                .doesNotContain("secret-failure-detail")
                .doesNotContain("Secret subject")
                .doesNotContain("secret-sender@example.com")
                .doesNotContain("secret-recipient@example.com")
                .doesNotContain("secret snippet")
                .doesNotContain("secret-file.pdf")
                .doesNotContain("secret body");

        org.mockito.Mockito.doReturn(gatewayMessage("old-fail", List.of()))
                .when(mailboxGateway).getMessage(ACCESS, "old-fail");
        given(mailMessageRepository.findReconciliationCandidates(ACCOUNT_ID, null, 100))
                .willReturn(List.of(failing));
        service.syncConnectedAccounts();

        verify(mailMessageRepository).reconcileMessageAttachments(
                eq(1L), eq(false), anyList());
        assertThat(capturedState().attachmentsReconciledAt()).isEqualTo(NOW);
    }

    @Test
    void reconciliationRunsIndependentlyOfNewMessageFailures() {
        MailMessageRecord candidate = reconciliationCandidate(5L, "old-5");
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(600),
                        MailSyncResult.SUCCESS, 1)));
        given(mailMessageRepository.findReconciliationCandidates(ACCOUNT_ID, null, 100))
                .willReturn(List.of(candidate));
        given(mailboxGateway.getMessage(ACCESS, "old-5"))
                .willReturn(gatewayMessage("old-5", List.of()));
        MailMessageSummary newMessage = summary("new-1", WATERMARK.plusSeconds(30));
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willReturn(new MailboxMessagePage(List.of(newMessage), null));
        given(mailMessageRepository.saveMessageWithAttachments(
                        any(MailMessageRecord.class), anyList()))
                .willThrow(new IllegalStateException("db failure"));

        service.syncConnectedAccounts();

        MailSyncState state = capturedState();
        assertThat(state.result()).isEqualTo(MailSyncResult.PARTIAL);
        assertThat(state.newMessagesCount()).isZero();
        assertThat(state.watermark()).isEqualTo(WATERMARK);
        assertThat(state.attachmentsReconciledAt()).isEqualTo(NOW);
        verify(mailMessageRepository).reconcileMessageAttachments(
                eq(5L), eq(false), anyList());
    }

    @Test
    void failedSyncsPreserveReconciliationMarkWithoutReconciling() {
        Instant previousMark = NOW.minusSeconds(7200);
        given(mailSyncStateRepository.findByAccountId(ACCOUNT_ID)).willReturn(Optional.of(
                new MailSyncState(ACCOUNT_ID, WATERMARK, NOW.minusSeconds(600),
                        MailSyncResult.SUCCESS, 1, previousMark)));
        given(tokenCipher.decrypt(ENCRYPTED))
                .willThrow(new TokenCipherException("decrypt failed"));

        service.syncConnectedAccounts();

        MailSyncState tokenFailed = capturedState();
        assertThat(tokenFailed.result()).isEqualTo(MailSyncResult.FAILED);
        assertThat(tokenFailed.attachmentsReconciledAt()).isEqualTo(previousMark);
        assertThat(tokenFailed.watermark()).isEqualTo(WATERMARK);
        verify(mailMessageRepository, never())
                .findReconciliationCandidates(anyLong(), any(), anyInt());
        verify(mailboxGateway, never()).getMessage(anyString(), anyString());

        org.mockito.Mockito.doReturn(REFRESH).when(tokenCipher).decrypt(ENCRYPTED);
        given(mailboxGateway.listMessages(eq(ACCESS), any(MailMessageQuery.class)))
                .willThrow(new MailboxGatewayException("boom"));
        service.syncConnectedAccounts();

        MailSyncState listingFailed = capturedState();
        assertThat(listingFailed.result()).isEqualTo(MailSyncResult.FAILED);
        assertThat(listingFailed.attachmentsReconciledAt()).isEqualTo(previousMark);
        assertThat(listingFailed.watermark()).isEqualTo(WATERMARK);
        verify(mailMessageRepository, never())
                .findReconciliationCandidates(anyLong(), any(), anyInt());
        verify(mailboxGateway, never()).getMessage(anyString(), anyString());
    }

    @Test
    void reconciliationUsesKeysetBatchesOfOneHundredCandidates() {
        List<MailMessageRecord> firstBatch = new ArrayList<>();
        for (long id = 1; id <= 100; id++) {
            firstBatch.add(reconciliationCandidate(id, "old-" + id));
        }
        MailMessageRecord last = reconciliationCandidate(150L, "old-150");
        given(mailMessageRepository.findReconciliationCandidates(ACCOUNT_ID, null, 100))
                .willReturn(firstBatch);
        given(mailMessageRepository.findReconciliationCandidates(ACCOUNT_ID, 100L, 100))
                .willReturn(List.of(last));
        given(mailboxGateway.getMessage(eq(ACCESS), anyString()))
                .willAnswer(invocation -> gatewayMessage(
                        invocation.getArgument(1), List.of()));

        service.syncConnectedAccounts();

        verify(mailMessageRepository, times(2))
                .findReconciliationCandidates(anyLong(), any(), anyInt());
        verify(mailMessageRepository).findReconciliationCandidates(ACCOUNT_ID, 100L, 100);
        verify(mailboxGateway, times(101)).getMessage(eq(ACCESS), anyString());
        verify(mailMessageRepository, times(101))
                .reconcileMessageAttachments(anyLong(), eq(false), anyList());
        assertThat(capturedState().attachmentsReconciledAt()).isEqualTo(NOW);
    }

    private static MailMessageRecord reconciliationCandidate(long id, String gmailMessageId) {
        return new MailMessageRecord(
                id, ACCOUNT_ID, gmailMessageId, "thread-" + gmailMessageId,
                "secret-sender@example.com", List.of("secret-recipient@example.com"),
                "Secret subject", NOW.minusSeconds(1000), NOW.minusSeconds(900), false,
                "secret snippet");
    }

    private static MailMessage gatewayMessage(String gmailMessageId, List<MailMessagePart> parts) {
        return new MailMessage(
                gmailMessageId, "thread-" + gmailMessageId, "Secret subject",
                "secret-sender@example.com", List.of("secret-recipient@example.com"),
                NOW.minusSeconds(1000), "secret snippet", !parts.isEmpty(), "secret body",
                parts);
    }

    private MailSyncService createService(MailSyncAsyncExecutor asyncExecutor, Instant startDate) {
        return new MailSyncService(
                mailAccountRepository,
                mailMessageRepository,
                mailSyncStateRepository,
                mailSyncLockPort,
                asyncExecutor,
                new MailboxAccessTokenProvider(tokenCipher, googleOAuthPort),
                mailboxGateway,
                authorization,
                CLOCK,
                startDate);
    }

    private MailSyncState capturedState() {
        ArgumentCaptor<MailSyncState> captor = ArgumentCaptor.forClass(MailSyncState.class);
        verify(mailSyncStateRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    private static MailMessageSummary summary(String id, Instant receivedAt) {
        return new MailMessageSummary(
                id, "thread-" + id, "Secret subject", "secret-sender@example.com",
                List.of("secret-recipient@example.com"), receivedAt, "secret snippet", false,
                List.of());
    }

    private static MailAccount connectedAccount() {
        return connectedAccount(ACCOUNT_ID);
    }

    private static MailAccount connectedAccount(long id) {
        return new MailAccount(
                id, "Mail", "user@example.com", null, GROUP_ID, MailAccountStatus.CONNECTED,
                ENCRYPTED, NOW.minusSeconds(1000), null, null, NOW.minusSeconds(2000), 1);
    }

    private static final class FakeLock implements MailSyncLock {

        private final AtomicBoolean closed = new AtomicBoolean(false);

        @Override
        public void close() {
            closed.set(true);
        }

        boolean isClosed() {
            return closed.get();
        }
    }

    private static final class RecordingExecutor implements MailSyncAsyncExecutor {

        private final List<Runnable> tasks = new ArrayList<>();

        @Override
        public void submit(Runnable task) {
            tasks.add(task);
        }

        void runAll() {
            new ArrayList<>(tasks).forEach(Runnable::run);
        }
    }
}
