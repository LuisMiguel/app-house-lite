package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.AuthorizeResult;
import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountEmailDuplicatedException;
import com.apphouse.mailbox.domain.model.MailAccountErrorReasons;
import com.apphouse.mailbox.domain.model.MailAccountInvalidStateException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.OAuthCallbackResult;
import com.apphouse.mailbox.domain.model.OAuthResult;
import com.apphouse.mailbox.domain.model.OAuthState;
import com.apphouse.mailbox.domain.model.OAuthTokens;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.OAuthRedirectPort;
import com.apphouse.mailbox.domain.port.out.OAuthStateSession;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

class MailAccountOAuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant CONNECTED_AT = Instant.parse("2026-12-20T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String GMAIL_READONLY =
            "https://www.googleapis.com/auth/gmail.readonly";
    private static final String STATE = "state-value";
    private static final String CODE = "code-secret";
    private static final String REFRESH = "refresh-secret";

    private final MailAccountRepository repository = mock(MailAccountRepository.class);
    private final OAuthStateSession stateSession = mock(OAuthStateSession.class);
    private final GoogleOAuthPort google = mock(GoogleOAuthPort.class);
    private final TokenCipher cipher = mock(TokenCipher.class);
    private final OAuthRedirectPort redirect = mock(OAuthRedirectPort.class);
    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final AuditLogRecorder audit = mock(AuditLogRecorder.class);
    private final MailAccountOAuthService service = new MailAccountOAuthService(
            repository, stateSession, google, cipher, redirect, authorization, audit, CLOCK);

    private final User actor = new User(
            20L, "admin@example.com", "Admin", "Root", UserStatus.APPROVED, 2L, NOW, NOW, null,
            0);
    private final AuthorizationContext adminContext = new AuthorizationContext(
            actor, ModuleRole.ADMIN, ScopeType.GROUP_SUBTREE,
            new AccessScope(Set.of(2L, 3L), false));

    @BeforeEach
    void setUp() {
        given(authorization.authorizeModule(actor.email(), "mailbox")).willReturn(adminContext);
        given(redirect.redirect(any(), nullable(Long.class))).willAnswer(invocation -> {
            OAuthResult result = invocation.getArgument(0);
            Long accountId = invocation.getArgument(1);
            return "http://localhost:4200/mantenimiento/correo?result=" + result
                    + "&account=" + (accountId == null ? "" : accountId);
        });
        given(repository.save(any(MailAccount.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void authorizeCreatesStateAndReturnsGoogleAuthorizationUrl() {
        MailAccount account = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(repository.findById(10L)).willReturn(Optional.of(account));
        given(stateSession.createState(10L, 20L)).willReturn("generated-state");
        given(google.authorizationUrl("generated-state"))
                .willReturn("https://accounts.google.com/o/oauth2/v2/auth?state=generated-state");

        AuthorizeResult result = service.authorize(actor.email(), 10L);

        assertThat(result.authorizationUrl())
                .isEqualTo("https://accounts.google.com/o/oauth2/v2/auth?state=generated-state");
        verify(authorization).authorizeModule(actor.email(), "mailbox");
        verify(stateSession).createState(10L, 20L);
        verify(google).authorizationUrl("generated-state");
    }

    @Test
    void authorizeRejectsDisabledMissingAndUnauthorizedAccounts() {
        MailAccount disabled = account(10L, MailAccountStatus.DISABLED, null, null);
        given(repository.findById(10L)).willReturn(Optional.of(disabled));

        assertThatThrownBy(() -> service.authorize(actor.email(), 10L))
                .isInstanceOf(MailAccountInvalidStateException.class);
        verify(stateSession, never()).createState(anyLong(), anyLong());

        assertThatThrownBy(() -> service.authorize(actor.email(), 99L))
                .isInstanceOf(MailAccountNotFoundException.class);
        assertThatThrownBy(() -> service.authorize(actor.email(), null))
                .isInstanceOf(MailAccountNotFoundException.class);

        doThrow(new WriteOperationForbiddenException("reader"))
                .when(authorization).requireWrite(adminContext);
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.authorize(actor.email(), 10L))
                .isInstanceOf(WriteOperationForbiddenException.class);
        verify(stateSession, never()).createState(anyLong(), anyLong());
        verifyNoInteractions(google);
    }

    @Test
    void handleCallbackConnectsPendingAccountEncryptsTokenAndAudits() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access-1", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access-1")).willReturn("  User@Gmail.com ");
        given(repository.findByEmailIgnoreCase("user@gmail.com")).willReturn(Optional.empty());
        given(cipher.encrypt(REFRESH)).willReturn("encrypted-refresh");

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.CONNECTED);
        assertThat(result.accountId()).isEqualTo(10L);
        assertThat(result.redirectUrl()).isEqualTo(
                "http://localhost:4200/mantenimiento/correo?result=CONNECTED&account=10");
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(saved.getValue().email()).isEqualTo("user@gmail.com");
        assertThat(saved.getValue().refreshTokenEncrypted()).isEqualTo("encrypted-refresh");
        assertThat(saved.getValue().connectedAt()).isEqualTo(NOW);
        assertThat(saved.getValue().lastErrorAt()).isNull();
        assertThat(saved.getValue().lastErrorMessage()).isNull();
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_ACCOUNT_CONNECTED);
        assertThat(event.entityType()).isEqualTo(AuditEntityTypes.MAIL_ACCOUNT);
        assertThat(event.entityId()).isEqualTo(10L);
        assertThat(event.groupId()).isEqualTo(2L);
        assertThat(event.previousValue()).containsEntry("status", "PENDING_AUTH");
        assertThat(event.newValue()).containsEntry("status", "CONNECTED");
        assertThat(event.previousValue().toString())
                .doesNotContain(REFRESH)
                .doesNotContain("user@gmail.com");
        assertThat(event.newValue().toString())
                .doesNotContain(REFRESH)
                .doesNotContain("user@gmail.com");
    }

    @Test
    void handleCallbackReconnectReplacesTokenForConnectedAndErrorAccounts() {
        MailAccount connected = new MailAccount(
                10L, "Mail", "user@gmail.com", 2L, MailAccountStatus.CONNECTED, "old-encrypted",
                CONNECTED_AT, null, null, NOW, 0);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(connected));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access-1", "new-refresh", GMAIL_READONLY));
        given(google.fetchProfileEmail("access-1")).willReturn("USER@gmail.com");
        given(repository.findByEmailIgnoreCase("user@gmail.com"))
                .willReturn(Optional.of(connected));
        given(cipher.encrypt("new-refresh")).willReturn("new-encrypted");

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.CONNECTED);
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().refreshTokenEncrypted()).isEqualTo("new-encrypted");
        assertThat(saved.getValue().connectedAt()).isEqualTo(NOW);
        assertThat(saved.getValue().email()).isEqualTo("user@gmail.com");
        assertThat(capturedSingleAudit().previousValue()).containsEntry("status", "CONNECTED");

        resetFlow();
        MailAccount error = new MailAccount(
                10L, "Mail", "user@gmail.com", 2L, MailAccountStatus.ERROR, "old-encrypted",
                CONNECTED_AT, CONNECTED_AT, MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR,
                NOW, 0);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(error));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access-1", "new-refresh", GMAIL_READONLY));
        given(google.fetchProfileEmail("access-1")).willReturn("user@gmail.com");
        given(repository.findByEmailIgnoreCase("user@gmail.com")).willReturn(Optional.of(error));
        given(cipher.encrypt("new-refresh")).willReturn("new-encrypted");

        OAuthCallbackResult second = service.handleCallback(STATE, CODE, null);

        assertThat(second.result()).isEqualTo(OAuthResult.CONNECTED);
        ArgumentCaptor<MailAccount> secondSaved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(secondSaved.capture());
        assertThat(secondSaved.getValue().status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(secondSaved.getValue().refreshTokenEncrypted()).isEqualTo("new-encrypted");
        assertThat(secondSaved.getValue().lastErrorAt()).isNull();
        assertThat(secondSaved.getValue().lastErrorMessage()).isNull();
        assertThat(capturedSingleAudit().previousValue()).containsEntry("status", "ERROR");
    }

    @Test
    void handleCallbackAccessDeniedAuditsUserDeniedWithoutChangingAccount() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));

        OAuthCallbackResult result = service.handleCallback(STATE, null, "access_denied");

        assertThat(result.result()).isEqualTo(OAuthResult.DENIED);
        assertThat(result.accountId()).isEqualTo(10L);
        assertThat(result.redirectUrl()).contains("result=DENIED").contains("account=10");
        verify(repository, never()).save(any());
        verifyNoInteractions(google, cipher);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.action()).isEqualTo(AuditActions.MAIL_ACCOUNT_ERROR);
        assertThat(event.previousValue()).containsEntry("status", "PENDING_AUTH");
        assertThat(event.newValue())
                .containsEntry("status", "PENDING_AUTH")
                .containsEntry("reason", "USER_DENIED");
    }

    @Test
    void handleCallbackAccessDeniedWithoutAccountAuditsReasonOnly() {
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.empty());

        OAuthCallbackResult result = service.handleCallback(STATE, null, "access_denied");

        assertThat(result.result()).isEqualTo(OAuthResult.DENIED);
        verify(repository, never()).save(any());
        AuditEvent event = capturedSingleAudit();
        assertThat(event.entityId()).isEqualTo(10L);
        assertThat(event.groupId()).isNull();
        assertThat(event.previousValue()).isNull();
        assertThat(event.newValue()).containsEntry("reason", "USER_DENIED");
    }

    @Test
    void handleCallbackInvalidStateReturnsErrorWithoutTouchingAccounts() {
        given(stateSession.consumeState("bad-state")).willReturn(Optional.empty());

        OAuthCallbackResult result = service.handleCallback("bad-state", CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        assertThat(result.accountId()).isNull();
        assertThat(result.redirectUrl()).isEqualTo(
                "http://localhost:4200/mantenimiento/correo?result=ERROR&account=");
        verifyNoInteractions(repository, google, cipher, audit);
    }

    @Test
    void handleCallbackGoogleErrorMarksAccountErrorKeepingConnectionData() {
        MailAccount connected = new MailAccount(
                10L, "Mail", "user@gmail.com", 2L, MailAccountStatus.CONNECTED, "encrypted",
                CONNECTED_AT, null, null, NOW, 0);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(connected));

        OAuthCallbackResult result = service.handleCallback(STATE, null, "server_error");

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        assertThat(result.redirectUrl()).contains("result=ERROR").contains("account=10");
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
        assertThat(saved.getValue().email()).isEqualTo("user@gmail.com");
        assertThat(saved.getValue().refreshTokenEncrypted()).isEqualTo("encrypted");
        assertThat(saved.getValue().connectedAt()).isEqualTo(CONNECTED_AT);
        assertThat(saved.getValue().lastErrorAt()).isEqualTo(NOW);
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR);
        verifyNoInteractions(google, cipher);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.previousValue()).containsEntry("status", "CONNECTED");
        assertThat(event.newValue())
                .containsEntry("status", "ERROR")
                .containsEntry("reason", "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR");
    }

    @Test
    void handleCallbackMissingCodeOrMissingAccountMarksErrorOrSkipsAccount() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));

        OAuthCallbackResult missingCode = service.handleCallback(STATE, "  ", null);

        assertThat(missingCode.result()).isEqualTo(OAuthResult.ERROR);
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
        verifyNoInteractions(google);

        resetFlow();
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(77L, 20L)));
        given(repository.findById(77L)).willReturn(Optional.empty());

        OAuthCallbackResult missingAccount = service.handleCallback(STATE, CODE, null);

        assertThat(missingAccount.result()).isEqualTo(OAuthResult.ERROR);
        assertThat(missingAccount.accountId()).isEqualTo(77L);
        verify(repository, never()).save(any());
        verifyNoInteractions(google);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.groupId()).isNull();
        assertThat(event.newValue()).containsEntry("reason", "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR");
    }

    @Test
    void handleCallbackDisabledAccountDoesNotChangeStateOrCallGoogle() {
        MailAccount disabled = account(10L, MailAccountStatus.DISABLED, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(disabled));

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        verify(repository, never()).save(any());
        verifyNoInteractions(google, cipher);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.previousValue()).containsEntry("status", "DISABLED");
        assertThat(event.newValue())
                .containsEntry("status", "DISABLED")
                .containsEntry("reason", "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR");
    }

    @Test
    void handleCallbackExchangeAuthRejectedMarksErrorAndLogsWithoutTokens() {
        MailAccount connected = new MailAccount(
                10L, "Mail", "user@gmail.com", 2L, MailAccountStatus.CONNECTED, "encrypted",
                CONNECTED_AT, null, null, NOW, 0);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(connected));
        given(google.exchangeAuthorizationCode(CODE))
                .willThrow(new GoogleAuthRejectedException("invalid_grant"));
        Logger logger = (Logger) LoggerFactory.getLogger(MailAccountOAuthService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

            assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
            ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
            verify(repository).save(saved.capture());
            assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
            assertThat(saved.getValue().email()).isEqualTo("user@gmail.com");
            assertThat(saved.getValue().refreshTokenEncrypted()).isEqualTo("encrypted");
            assertThat(saved.getValue().lastErrorMessage())
                    .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED);
            assertThat(appender.list).hasSize(1);
            String message = appender.list.get(0).getFormattedMessage();
            assertThat(message)
                    .contains("account id=10")
                    .contains("MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED")
                    .doesNotContain(CODE)
                    .doesNotContain("refresh-secret");
            assertThat(capturedSingleAudit().newValue())
                    .containsEntry("reason", "MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED");
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void handleCallbackExchangeOtherFailureMarksError() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willThrow(new IllegalStateException("network"));

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR);
        verifyNoInteractions(cipher);
    }

    @Test
    void handleCallbackRejectsMissingRefreshTokenAccessTokenOrScope() {
        assertTokenResponseRejected(null);
        assertTokenResponseRejected(new OAuthTokens(" ", REFRESH, GMAIL_READONLY));
        assertTokenResponseRejected(new OAuthTokens("access", " ", GMAIL_READONLY));
        assertTokenResponseRejected(new OAuthTokens("access", REFRESH, null));
        assertTokenResponseRejected(new OAuthTokens("access", REFRESH, "openid email"));
        assertTokenResponseRejected(new OAuthTokens("access", REFRESH, ""));
    }

    @Test
    void handleCallbackAcceptsScopeListContainingReadOnly() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, "openid " + GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willReturn("user@gmail.com");
        given(repository.findByEmailIgnoreCase("user@gmail.com")).willReturn(Optional.empty());
        given(cipher.encrypt(REFRESH)).willReturn("encrypted");

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.CONNECTED);
    }

    @Test
    void handleCallbackProfileFailuresMarkError() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access"))
                .willThrow(new GoogleAuthRejectedException("401"));

        OAuthCallbackResult rejected = service.handleCallback(STATE, CODE, null);
        assertThat(rejected.result()).isEqualTo(OAuthResult.ERROR);
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED);
        verify(cipher, never()).encrypt(anyString());

        resetFlow();
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willThrow(new IllegalStateException("network"));

        assertThat(service.handleCallback(STATE, CODE, null).result())
                .isEqualTo(OAuthResult.ERROR);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR);

        resetFlow();
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willReturn("   ");

        assertThat(service.handleCallback(STATE, CODE, null).result())
                .isEqualTo(OAuthResult.ERROR);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR);
        verify(cipher, never()).encrypt(anyString());
    }

    @Test
    void handleCallbackDuplicatedEmailKeepsConnectionDataAndRecordsReason() {
        MailAccount connected = new MailAccount(
                10L, "Mail", "mine@gmail.com", 2L, MailAccountStatus.CONNECTED, "encrypted",
                CONNECTED_AT, null, null, NOW, 0);
        MailAccount other = new MailAccount(
                99L, "Other", "user@gmail.com", 3L, MailAccountStatus.CONNECTED, "other-encrypted",
                CONNECTED_AT, null, null, NOW, 0);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(connected));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willReturn("User@Gmail.com");
        given(repository.findByEmailIgnoreCase("user@gmail.com"))
                .willReturn(Optional.of(other));

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        assertThat(result.accountId()).isEqualTo(10L);
        verify(cipher, never()).encrypt(anyString());
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(saved.getValue().email()).isEqualTo("mine@gmail.com");
        assertThat(saved.getValue().refreshTokenEncrypted()).isEqualTo("encrypted");
        assertThat(saved.getValue().connectedAt()).isEqualTo(CONNECTED_AT);
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_DUPLICATED);
        assertThat(saved.getValue().lastErrorAt()).isEqualTo(NOW);
        AuditEvent event = capturedSingleAudit();
        assertThat(event.previousValue()).containsEntry("status", "CONNECTED");
        assertThat(event.newValue())
                .containsEntry("status", "CONNECTED")
                .containsEntry("reason", "MAIL_ACCOUNT_EMAIL_DUPLICATED");
    }

    @Test
    void handleCallbackEmailMismatchKeepsConnectionDataAndRecordsReason() {
        MailAccount connected = new MailAccount(
                10L, "Mail", "mine@gmail.com", 2L, MailAccountStatus.CONNECTED, "encrypted",
                CONNECTED_AT, null, null, NOW, 0);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(connected));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willReturn("other@gmail.com");
        given(repository.findByEmailIgnoreCase("other@gmail.com")).willReturn(Optional.empty());

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        verify(cipher, never()).encrypt(anyString());
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(saved.getValue().email()).isEqualTo("mine@gmail.com");
        assertThat(saved.getValue().refreshTokenEncrypted()).isEqualTo("encrypted");
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_MISMATCH);
        assertThat(capturedSingleAudit().newValue())
                .containsEntry("reason", "MAIL_ACCOUNT_EMAIL_MISMATCH");
    }

    @Test
    void handleCallbackSaveDuplicateRaceRecordsDuplicatedReason() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willReturn("user@gmail.com");
        given(repository.findByEmailIgnoreCase("user@gmail.com")).willReturn(Optional.empty());
        given(cipher.encrypt(REFRESH)).willReturn("encrypted");
        given(repository.save(any(MailAccount.class)))
                .willThrow(new MailAccountEmailDuplicatedException("race"))
                .willAnswer(invocation -> invocation.getArgument(0));

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository, org.mockito.Mockito.times(2)).save(saved.capture());
        MailAccount finalSave = saved.getAllValues().get(1);
        assertThat(finalSave.status()).isEqualTo(MailAccountStatus.PENDING_AUTH);
        assertThat(finalSave.email()).isNull();
        assertThat(finalSave.refreshTokenEncrypted()).isNull();
        assertThat(finalSave.lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_EMAIL_DUPLICATED);
    }

    @Test
    void handleCallbackCipherFailureMarksError() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willReturn("user@gmail.com");
        given(repository.findByEmailIgnoreCase("user@gmail.com")).willReturn(Optional.empty());
        given(cipher.encrypt(REFRESH)).willThrow(new IllegalStateException("crypto"));

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR);
    }

    @Test
    void handleCallbackAuditFailureDoesNotChangeConnectedResult() {
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE))
                .willReturn(new OAuthTokens("access", REFRESH, GMAIL_READONLY));
        given(google.fetchProfileEmail("access")).willReturn("user@gmail.com");
        given(repository.findByEmailIgnoreCase("user@gmail.com")).willReturn(Optional.empty());
        given(cipher.encrypt(REFRESH)).willReturn("encrypted");
        doThrow(new IllegalStateException("audit down"))
                .when(audit).record(any(AuditEvent.class));

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.CONNECTED);
    }

    private void assertTokenResponseRejected(OAuthTokens tokens) {
        resetFlow();
        MailAccount pending = account(10L, MailAccountStatus.PENDING_AUTH, null, null);
        given(stateSession.consumeState(STATE)).willReturn(Optional.of(new OAuthState(10L, 20L)));
        given(repository.findById(10L)).willReturn(Optional.of(pending));
        given(google.exchangeAuthorizationCode(CODE)).willReturn(tokens);

        OAuthCallbackResult result = service.handleCallback(STATE, CODE, null);

        assertThat(result.result()).isEqualTo(OAuthResult.ERROR);
        ArgumentCaptor<MailAccount> saved = ArgumentCaptor.forClass(MailAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(MailAccountStatus.ERROR);
        assertThat(saved.getValue().lastErrorMessage())
                .isEqualTo(MailAccountErrorReasons.MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR);
        verify(google, never()).fetchProfileEmail(anyString());
        verify(cipher, never()).encrypt(anyString());
        assertThat(capturedSingleAudit().newValue())
                .containsEntry("reason", "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR");
    }

    private void resetFlow() {
        org.mockito.Mockito.reset(repository, google, cipher, audit, redirect, stateSession);
        given(repository.save(any(MailAccount.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(redirect.redirect(any(), nullable(Long.class))).willAnswer(invocation -> {
            OAuthResult result = invocation.getArgument(0);
            Long accountId = invocation.getArgument(1);
            return "http://localhost:4200/mantenimiento/correo?result=" + result
                    + "&account=" + (accountId == null ? "" : accountId);
        });
    }

    private AuditEvent capturedSingleAudit() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit).record(captor.capture());
        return captor.getValue();
    }

    private static MailAccount account(
            Long id, MailAccountStatus status, String email, String token) {
        return new MailAccount(
                id, "Mail", email, 2L, status, token,
                status == MailAccountStatus.CONNECTED ? CONNECTED_AT : null,
                null, null, NOW, 0);
    }
}
