package com.apphouse.mailbox.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.auth.infrastructure.config.AuthSettings;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.application.service.MailAccountOAuthService;
import com.apphouse.mailbox.application.service.MailAccountService;
import com.apphouse.mailbox.application.service.MailMessageService;
import com.apphouse.mailbox.application.service.MailSyncService;
import com.apphouse.mailbox.application.service.MailboxAccessTokenProvider;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailSyncAsyncExecutor;
import com.apphouse.mailbox.domain.port.out.MailSyncLockPort;
import com.apphouse.mailbox.domain.port.out.OAuthStateSession;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailbox.infrastructure.crypto.AesGcmTokenCipher;
import com.apphouse.mailbox.infrastructure.google.GmailMailboxGateway;
import com.apphouse.mailbox.infrastructure.google.GoogleOAuthClient;
import com.apphouse.mailbox.infrastructure.oauth.HttpSessionOAuthStateStore;
import com.apphouse.mailbox.infrastructure.oauth.MailboxFrontendRedirects;
import com.apphouse.mailbox.infrastructure.persistence.MailAccountMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailAccountPersistenceAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailAccountSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailMessageMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailMessagePersistenceAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailMessageSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailSyncStateMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailSyncStatePersistenceAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailSyncStateSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailAccountUsageAdapter;
import com.apphouse.mailbox.infrastructure.scheduler.MailSyncScheduler;
import com.apphouse.mailbox.infrastructure.scheduling.MailSyncAsyncExecutorAdapter;
import com.apphouse.mailbox.infrastructure.scheduling.MailSyncLockAdapter;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

class MailboxConfigurationTest {

    private static final String KEY_B64 = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    private final MailboxConfiguration configuration = new MailboxConfiguration();

    @Test
    void wiresMailboxBeans() {
        MailboxSettings settings = settings();
        RestClient restClient = configuration.googleRestClient();
        MailAccountMapper mapper = configuration.mailAccountMapper();
        MailAccountPersistenceAdapter repository = (MailAccountPersistenceAdapter)
                configuration.mailAccountRepository(
                        mock(MailAccountSpringDataRepository.class), mapper);
        MailMessageMapper messageMapper = configuration.mailMessageMapper();
        MailAttachmentMapper attachmentMapper = configuration.mailAttachmentMapper();
        MailMessagePersistenceAdapter messageRepository = (MailMessagePersistenceAdapter)
                configuration.mailMessageRepository(
                        mock(MailMessageSpringDataRepository.class),
                        mock(MailAttachmentSpringDataRepository.class),
                        messageMapper,
                        attachmentMapper);
        MailSyncStatePersistenceAdapter syncStateRepository =
                (MailSyncStatePersistenceAdapter) configuration.mailSyncStateRepository(
                        mock(MailSyncStateSpringDataRepository.class),
                        configuration.mailSyncStateMapper());
        MailAccountUsageAdapter usagePort =
                (MailAccountUsageAdapter) configuration.mailAccountUsagePort(messageRepository, accountId -> false);
        TokenCipher tokenCipher = configuration.tokenCipher(settings);
        OAuthStateSession stateSession = configuration.oauthStateSession(settings);
        MailboxFrontendRedirects redirects = (MailboxFrontendRedirects)
                configuration.oauthRedirectPort(
                        AuthSettings.from("gmail.com", "http://localhost:4200"));
        GoogleOAuthClient oauthClient = (GoogleOAuthClient)
                configuration.googleOAuthPort(restClient, settings);
        MailboxGateway gateway = configuration.mailboxGateway(restClient);
        MailSyncLockPort lockPort = configuration.mailSyncLockPort(
                mock(LockProvider.class), mock(JdbcTemplate.class), "30m", "0s");
        ThreadPoolTaskExecutor executor = configuration.mailSyncThreadPoolTaskExecutor();
        MailSyncAsyncExecutor asyncExecutor =
                configuration.mailSyncAsyncExecutor(executor);

        assertThat(settings.clientId()).isEqualTo("client-id");
        assertThat(settings.syncStartDate()).isNotNull();
        assertThat(restClient).isNotNull();
        assertThat(mapper).isNotNull();
        assertThat(messageMapper).isNotNull();
        assertThat(attachmentMapper).isNotNull();
        assertThat(repository).isNotNull();
        assertThat(messageRepository).isNotNull();
        assertThat(syncStateRepository).isNotNull();
        assertThat(usagePort.hasData(1L)).isFalse();
        assertThat(tokenCipher).isInstanceOf(AesGcmTokenCipher.class);
        assertThat(stateSession).isInstanceOf(HttpSessionOAuthStateStore.class);
        assertThat(redirects).isInstanceOf(MailboxFrontendRedirects.class);
        assertThat(oauthClient).isInstanceOf(GoogleOAuthClient.class);
        assertThat(gateway).isInstanceOf(GmailMailboxGateway.class);
        assertThat(lockPort).isInstanceOf(MailSyncLockAdapter.class);
        assertThat(asyncExecutor).isInstanceOf(MailSyncAsyncExecutorAdapter.class);
    }

    @Test
    void wiresUseCasesAndScheduler() {
        MailboxSettings settings = settings();
        MailAccountPersistenceAdapter repository = (MailAccountPersistenceAdapter)
                configuration.mailAccountRepository(
                        mock(MailAccountSpringDataRepository.class),
                        configuration.mailAccountMapper());
        MailMessageRepository messageRepository =
                (MailMessageRepository) configuration.mailMessageRepository(
                        mock(MailMessageSpringDataRepository.class),
                        mock(MailAttachmentSpringDataRepository.class),
                        configuration.mailMessageMapper(),
                        configuration.mailAttachmentMapper());
        com.apphouse.mailbox.domain.port.out.MailSyncStateRepository syncStateRepository =
                configuration.mailSyncStateRepository(
                        mock(MailSyncStateSpringDataRepository.class),
                        configuration.mailSyncStateMapper());
        MailAccountUsageAdapter usagePort =
                (MailAccountUsageAdapter) configuration.mailAccountUsagePort(messageRepository, accountId -> false);
        TokenCipher tokenCipher = configuration.tokenCipher(settings);
        OAuthStateSession stateSession = configuration.oauthStateSession(settings);
        MailboxFrontendRedirects redirects = (MailboxFrontendRedirects)
                configuration.oauthRedirectPort(
                        AuthSettings.from("gmail.com", "http://localhost:4200"));
        GoogleOAuthClient oauthClient = (GoogleOAuthClient)
                configuration.googleOAuthPort(configuration.googleRestClient(), settings);
        MailboxGateway gateway = configuration.mailboxGateway(configuration.googleRestClient());
        MailSyncLockPort lockPort = configuration.mailSyncLockPort(
                mock(LockProvider.class), mock(JdbcTemplate.class), "30m", "0s");
        ThreadPoolTaskExecutor executor = configuration.mailSyncThreadPoolTaskExecutor();
        executor.initialize();
        MailSyncAsyncExecutor asyncExecutor =
                configuration.mailSyncAsyncExecutor(executor);
        MailboxAccessTokenProvider tokenProvider =
                configuration.mailboxAccessTokenProvider(tokenCipher, oauthClient);
        AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
        AuditLogRecorder audit = mock(AuditLogRecorder.class);

        assertThat(configuration.mailAccountUseCase(
                        repository, usagePort, tokenCipher, oauthClient, authorization, audit))
                .isInstanceOf(MailAccountService.class);
        assertThat(configuration.mailAccountOAuthUseCase(
                        repository, stateSession, oauthClient, tokenCipher, redirects,
                        authorization, audit))
                .isInstanceOf(MailAccountOAuthService.class);
        assertThat(configuration.mailSyncUseCase(
                        repository, messageRepository, syncStateRepository, lockPort,
                        asyncExecutor, tokenProvider, gateway, authorization, settings))
                .isInstanceOf(MailSyncService.class);
        assertThat(configuration.mailMessageUseCase(
                        messageRepository, repository, authorization))
                .isInstanceOf(MailMessageService.class);
        assertThat(configuration.mailSyncScheduler(
                        configuration.mailSyncUseCase(
                                repository, messageRepository, syncStateRepository, lockPort,
                                asyncExecutor, tokenProvider, gateway, authorization,
                                settings)))
                .isInstanceOf(MailSyncScheduler.class);
    }

    @Test
    void mailboxSettingsBeanFailsFastOnInvalidConfiguration() {
        assertThatThrownBy(() -> configuration.mailboxSettings(
                "", "client-secret", "http://localhost:8080/cb", KEY_B64, "10m", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GOOGLE_CLIENT_ID");
        assertThatThrownBy(() -> configuration.mailboxSettings(
                "client-id", "client-secret", "not-a-url", KEY_B64, "10m", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_OAUTH_REDIRECT_URI");
        assertThatThrownBy(() -> configuration.mailboxSettings(
                "client-id", "client-secret", "http://localhost:8080/cb", KEY_B64, "10m",
                "not-a-date"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_SYNC_START_DATE")
                .hasMessageNotContaining("not-a-date");
    }

    @Test
    void lockDurationPropertiesUseDefaultsWhenBlankAndRejectInvalidValues() {
        assertThat(configuration.mailSyncLockPort(
                mock(LockProvider.class), mock(JdbcTemplate.class), "", " "))
                .isInstanceOf(MailSyncLockAdapter.class);
        assertThatThrownBy(() -> configuration.mailSyncLockPort(
                mock(LockProvider.class), mock(JdbcTemplate.class), "abc", "0s"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_SYNC_LOCK_AT_MOST_FOR");
        assertThatThrownBy(() -> configuration.mailSyncLockPort(
                mock(LockProvider.class), mock(JdbcTemplate.class), "30m", "abc"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_SYNC_LOCK_AT_LEAST_FOR");
        assertThatThrownBy(() -> configuration.mailSyncLockPort(
                mock(LockProvider.class), mock(JdbcTemplate.class), "0s", "0s"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private MailboxSettings settings() {
        return configuration.mailboxSettings(
                "client-id", "client-secret",
                "http://localhost:8080/api/v1/mailbox/oauth/callback", KEY_B64, "10m",
                "2026-01-01");
    }
}
