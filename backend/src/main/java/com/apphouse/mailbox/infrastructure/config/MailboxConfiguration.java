package com.apphouse.mailbox.infrastructure.config;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.auth.infrastructure.config.AuthSettings;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.application.service.MailAccountOAuthService;
import com.apphouse.mailbox.application.service.MailAccountService;
import com.apphouse.mailbox.application.service.MailAttachmentDownloadService;
import com.apphouse.mailbox.application.service.MailAttachmentRetentionService;
import com.apphouse.mailbox.application.service.MailMessageService;
import com.apphouse.mailbox.application.service.MailSyncService;
import com.apphouse.mailbox.application.service.MailboxAccessTokenProvider;
import com.apphouse.mailbox.domain.model.MailAttachmentSettings;
import com.apphouse.mailbox.domain.port.in.MailAccountOAuthUseCase;
import com.apphouse.mailbox.domain.port.in.MailAccountUseCase;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.in.MailAttachmentRetentionUseCase;
import com.apphouse.mailbox.domain.port.in.MailMessageUseCase;
import com.apphouse.mailbox.domain.port.in.MailSyncUseCase;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailSyncAsyncExecutor;
import com.apphouse.mailbox.domain.port.out.MailSyncLockPort;
import com.apphouse.mailbox.domain.port.out.MailSyncStateRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.OAuthRedirectPort;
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
import com.apphouse.mailbox.infrastructure.persistence.MailAccountUsageAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentPersistenceAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailMessageMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailMessagePersistenceAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailMessageSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailSyncStateMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailSyncStatePersistenceAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailSyncStateSpringDataRepository;
import com.apphouse.mailbox.infrastructure.scheduler.MailAttachmentRetentionScheduler;
import com.apphouse.mailbox.infrastructure.scheduler.MailSyncScheduler;
import com.apphouse.mailbox.infrastructure.scheduling.MailAttachmentLockAdapter;
import com.apphouse.mailbox.infrastructure.scheduling.MailSyncAsyncExecutorAdapter;
import com.apphouse.mailbox.infrastructure.scheduling.MailSyncLockAdapter;
import com.apphouse.mailbox.infrastructure.storage.FileSystemMailAttachmentStorage;
import java.net.http.HttpClient;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.javacrumbs.shedlock.core.LockProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

/**
 * Wiring de beans del módulo {@code mailbox} (constructor injection, sin anotaciones en dominio).
 * {@code MailboxSettings} valida las variables de Google, redirect URI, clave, TTL y fecha de
 * inicio al arrancar.
 */
@Configuration
public class MailboxConfiguration {

    private static final Duration GOOGLE_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration GOOGLE_READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAIL_SYNC_CORE_POOL_SIZE = 2;
    private static final int MAIL_SYNC_MAX_POOL_SIZE = 2;
    private static final int MAIL_SYNC_QUEUE_CAPACITY = 50;
    private static final int ATTACHMENT_DOWNLOAD_CORE_POOL_SIZE = 2;
    private static final int ATTACHMENT_DOWNLOAD_MAX_POOL_SIZE = 2;
    private static final int ATTACHMENT_DOWNLOAD_QUEUE_CAPACITY = 20;
    private static final Pattern SHORT_DURATION =
            Pattern.compile("^(\\d+)(ms|s|m|h|d)$");

    @Bean
    public MailboxSettings mailboxSettings(
            @Value("${app.mailbox.google.client-id:}") String clientId,
            @Value("${app.mailbox.google.client-secret:}") String clientSecret,
            @Value("${app.mailbox.google.redirect-uri:}") String redirectUri,
            @Value("${app.mailbox.token-encryption-key:}") String tokenEncryptionKey,
            @Value("${app.mailbox.oauth.state-ttl:10m}") String oauthStateTtl,
            @Value("${app.mailbox.sync.start-date:}") String syncStartDate) {
        return MailboxSettings.from(
                clientId, clientSecret, redirectUri, tokenEncryptionKey, oauthStateTtl,
                syncStartDate);
    }

    @Bean
    public RestClient googleRestClient() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(GOOGLE_CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(GOOGLE_READ_TIMEOUT);
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    @Bean
    public MailAccountMapper mailAccountMapper() {
        return new MailAccountMapper();
    }

    @Bean
    public MailMessageMapper mailMessageMapper() {
        return new MailMessageMapper();
    }

    @Bean
    public MailAttachmentMapper mailAttachmentMapper() {
        return new MailAttachmentMapper();
    }

    @Bean
    public MailSyncStateMapper mailSyncStateMapper() {
        return new MailSyncStateMapper();
    }

    @Bean
    public MailAttachmentRepository mailAttachmentRepository(
            MailAttachmentSpringDataRepository repository, MailAttachmentMapper mapper) {
        return new MailAttachmentPersistenceAdapter(repository, mapper);
    }

    @Bean
    public MailAccountRepository mailAccountRepository(
            MailAccountSpringDataRepository repository, MailAccountMapper mapper) {
        return new MailAccountPersistenceAdapter(repository, mapper);
    }

    @Bean
    public MailMessageRepository mailMessageRepository(
            MailMessageSpringDataRepository messageRepository,
            MailAttachmentSpringDataRepository attachmentRepository,
            MailMessageMapper messageMapper,
            MailAttachmentMapper attachmentMapper) {
        return new MailMessagePersistenceAdapter(
                messageRepository, attachmentRepository, messageMapper, attachmentMapper);
    }

    @Bean
    public MailSyncStateRepository mailSyncStateRepository(
            MailSyncStateSpringDataRepository repository, MailSyncStateMapper mapper) {
        return new MailSyncStatePersistenceAdapter(repository, mapper);
    }

    @Bean
    public MailAccountUsagePort mailAccountUsagePort(
            MailMessageRepository mailMessageRepository,
            MailFilterUsagePort mailFilterUsagePort) {
        return new MailAccountUsageAdapter(mailMessageRepository, mailFilterUsagePort);
    }

    @Bean
    public TokenCipher tokenCipher(MailboxSettings settings) {
        return new AesGcmTokenCipher(settings.tokenEncryptionKey());
    }

    @Bean
    public OAuthStateSession oauthStateSession(MailboxSettings settings) {
        return new HttpSessionOAuthStateStore(settings.oauthStateTtl(), Clock.systemUTC());
    }

    @Bean
    public OAuthRedirectPort oauthRedirectPort(AuthSettings authSettings) {
        return new MailboxFrontendRedirects(authSettings.frontendUrl());
    }

    @Bean
    public GoogleOAuthPort googleOAuthPort(
            RestClient googleRestClient, MailboxSettings settings) {
        return new GoogleOAuthClient(googleRestClient, settings);
    }

    @Bean
    public MailboxGateway mailboxGateway(RestClient googleRestClient) {
        return new GmailMailboxGateway(googleRestClient);
    }

    @Bean
    public MailAttachmentSettings mailAttachmentSettings(
            @Value("${app.mailbox.attachments.max-size-bytes:}") String rawMaxSizeBytes,
            @Value("${app.mailbox.attachments.download-timeout:}") String rawDownloadTimeout,
            @Value("${app.mailbox.attachments.retention-days:}") String rawRetentionDays) {
        return MailAttachmentSettings.from(
                rawMaxSizeBytes, rawDownloadTimeout, rawRetentionDays);
    }

    @Bean
    public MailAttachmentStoragePort mailAttachmentStoragePort(
            @Value("${app.mailbox.attachments.base-dir:/data/attachments}") String baseDir) {
        if (baseDir == null || baseDir.isBlank()) {
            throw new IllegalStateException(
                    "app.mailbox.attachments.base-dir "
                            + "(APP_MAILBOX_ATTACHMENTS_BASE_DIR) must not be blank");
        }
        Path path;
        try {
            path = Path.of(baseDir.trim());
        } catch (InvalidPathException ex) {
            throw new IllegalStateException(
                    "app.mailbox.attachments.base-dir "
                            + "(APP_MAILBOX_ATTACHMENTS_BASE_DIR) must be a valid path");
        }
        return new FileSystemMailAttachmentStorage(path);
    }

    @Bean
    public MailboxAccessTokenProvider mailboxAccessTokenProvider(
            TokenCipher tokenCipher, GoogleOAuthPort googleOAuthPort) {
        return new MailboxAccessTokenProvider(tokenCipher, googleOAuthPort);
    }

    @Bean
    public MailAttachmentLockPort mailAttachmentLockPort(
            LockProvider lockProvider,
            MailAttachmentSettings mailAttachmentSettings,
            @Value("${app.scheduling.mail-attachment-download.lock-at-most-for:30m}")
                    String lockAtMostForRaw,
            @Value("${app.scheduling.mail-attachment-download.lock-at-least-for:0s}")
                    String lockAtLeastForRaw) {
        Duration lockAtMostFor = parseDurationProperty(
                lockAtMostForRaw, "30m",
                "app.scheduling.mail-attachment-download.lock-at-most-for "
                        + "(APP_SCHEDULING_MAIL_ATTACHMENT_DOWNLOAD_LOCK_AT_MOST_FOR)");
        Duration lockAtLeastFor = parseDurationProperty(
                lockAtLeastForRaw, "0s",
                "app.scheduling.mail-attachment-download.lock-at-least-for "
                        + "(APP_SCHEDULING_MAIL_ATTACHMENT_DOWNLOAD_LOCK_AT_LEAST_FOR)");
        Duration attachmentLockAtMostFor =
                mailAttachmentSettings.downloadTimeout().plus(Duration.ofMinutes(1));
        return new MailAttachmentLockAdapter(
                lockProvider, lockAtMostFor, lockAtLeastFor, attachmentLockAtMostFor);
    }

    @Bean
    public MailSyncLockPort mailSyncLockPort(
            LockProvider lockProvider,
            JdbcTemplate jdbcTemplate,
            @Value("${app.scheduling.mail-sync.lock-at-most-for:30m}")
                    String lockAtMostForRaw,
            @Value("${app.scheduling.mail-sync.lock-at-least-for:0s}")
                    String lockAtLeastForRaw) {
        Duration lockAtMostFor = parseDurationProperty(
                lockAtMostForRaw, "30m",
                "app.scheduling.mail-sync.lock-at-most-for "
                        + "(APP_SCHEDULING_MAIL_SYNC_LOCK_AT_MOST_FOR)");
        Duration lockAtLeastFor = parseDurationProperty(
                lockAtLeastForRaw, "0s",
                "app.scheduling.mail-sync.lock-at-least-for "
                        + "(APP_SCHEDULING_MAIL_SYNC_LOCK_AT_LEAST_FOR)");
        return new MailSyncLockAdapter(
                lockProvider, jdbcTemplate, lockAtMostFor, lockAtLeastFor);
    }

    private static Duration parseDurationProperty(
            String rawValue, String defaultValue, String propertyName) {
        String value = rawValue == null || rawValue.isBlank() ? defaultValue : rawValue.trim();
        try {
            Matcher matcher = SHORT_DURATION.matcher(value);
            if (matcher.matches()) {
                long amount = Long.parseLong(matcher.group(1));
                return switch (matcher.group(2)) {
                    case "ms" -> Duration.ofMillis(amount);
                    case "s" -> Duration.ofSeconds(amount);
                    case "m" -> Duration.ofMinutes(amount);
                    case "h" -> Duration.ofHours(amount);
                    case "d" -> Duration.ofDays(amount);
                    default -> throw invalidDuration(propertyName);
                };
            }
            return Duration.parse(value);
        } catch (RuntimeException ex) {
            throw invalidDuration(propertyName);
        }
    }

    private static IllegalStateException invalidDuration(String propertyName) {
        return new IllegalStateException(propertyName + " must be a valid duration");
    }

    @Bean(name = "mailSyncThreadPoolTaskExecutor")
    public ThreadPoolTaskExecutor mailSyncThreadPoolTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(MAIL_SYNC_CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAIL_SYNC_MAX_POOL_SIZE);
        executor.setQueueCapacity(MAIL_SYNC_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("mail-sync-");
        return executor;
    }

    @Bean(name = "attachmentDownloadThreadPoolTaskExecutor")
    public ThreadPoolTaskExecutor attachmentDownloadThreadPoolTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(ATTACHMENT_DOWNLOAD_CORE_POOL_SIZE);
        executor.setMaxPoolSize(ATTACHMENT_DOWNLOAD_MAX_POOL_SIZE);
        executor.setQueueCapacity(ATTACHMENT_DOWNLOAD_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("attachment-download-");
        return executor;
    }

    @Bean
    public MailSyncAsyncExecutor mailSyncAsyncExecutor(
            @Qualifier("mailSyncThreadPoolTaskExecutor") ThreadPoolTaskExecutor executor) {
        return new MailSyncAsyncExecutorAdapter(executor);
    }

    @Bean
    public MailAccountUseCase mailAccountUseCase(
            MailAccountRepository mailAccountRepository,
            MailAccountUsagePort mailAccountUsagePort,
            TokenCipher tokenCipher,
            GoogleOAuthPort googleOAuthPort,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder) {
        return new MailAccountService(
                mailAccountRepository,
                mailAccountUsagePort,
                tokenCipher,
                googleOAuthPort,
                authorizationUseCase,
                auditLogRecorder,
                Clock.systemUTC());
    }

    @Bean
    public MailAccountOAuthUseCase mailAccountOAuthUseCase(
            MailAccountRepository mailAccountRepository,
            OAuthStateSession oauthStateSession,
            GoogleOAuthPort googleOAuthPort,
            TokenCipher tokenCipher,
            OAuthRedirectPort oauthRedirectPort,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder) {
        return new MailAccountOAuthService(
                mailAccountRepository,
                oauthStateSession,
                googleOAuthPort,
                tokenCipher,
                oauthRedirectPort,
                authorizationUseCase,
                auditLogRecorder,
                Clock.systemUTC());
    }

    @Bean
    public MailSyncUseCase mailSyncUseCase(
            MailAccountRepository mailAccountRepository,
            MailMessageRepository mailMessageRepository,
            MailSyncStateRepository mailSyncStateRepository,
            MailSyncLockPort mailSyncLockPort,
            MailSyncAsyncExecutor mailSyncAsyncExecutor,
            MailboxAccessTokenProvider mailboxAccessTokenProvider,
            MailboxGateway mailboxGateway,
            AuthorizationUseCase authorizationUseCase,
            MailboxSettings settings) {
        return new MailSyncService(
                mailAccountRepository,
                mailMessageRepository,
                mailSyncStateRepository,
                mailSyncLockPort,
                mailSyncAsyncExecutor,
                mailboxAccessTokenProvider,
                mailboxGateway,
                authorizationUseCase,
                Clock.systemUTC(),
                settings.syncStartDate());
    }

    @Bean
    public MailAttachmentDownloadUseCase mailAttachmentDownloadUseCase(
            MailAttachmentRepository mailAttachmentRepository,
            MailAccountRepository mailAccountRepository,
            MailMessageRepository mailMessageRepository,
            MailboxGateway mailboxGateway,
            MailboxAccessTokenProvider mailboxAccessTokenProvider,
            MailAttachmentStoragePort mailAttachmentStoragePort,
            MailAttachmentLockPort mailAttachmentLockPort,
            MailAttachmentSettings mailAttachmentSettings,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder,
            @Qualifier("attachmentDownloadThreadPoolTaskExecutor")
                    ThreadPoolTaskExecutor attachmentDownloadExecutor) {
        return new MailAttachmentDownloadService(
                mailAttachmentRepository,
                mailAccountRepository,
                mailMessageRepository,
                mailboxGateway,
                mailboxAccessTokenProvider,
                mailAttachmentStoragePort,
                mailAttachmentLockPort,
                mailAttachmentSettings,
                authorizationUseCase,
                auditLogRecorder,
                attachmentDownloadExecutor,
                Clock.systemUTC());
    }

    @Bean
    public MailAttachmentRetentionUseCase mailAttachmentRetentionUseCase(
            MailAttachmentRepository mailAttachmentRepository,
            MailAttachmentStoragePort mailAttachmentStoragePort,
            MailAttachmentLockPort mailAttachmentLockPort,
            MailAttachmentSettings mailAttachmentSettings) {
        return new MailAttachmentRetentionService(
                mailAttachmentRepository,
                mailAttachmentStoragePort,
                mailAttachmentLockPort,
                mailAttachmentSettings,
                Clock.systemUTC());
    }

    @Bean
    public MailAttachmentRetentionScheduler mailAttachmentRetentionScheduler(
            MailAttachmentRetentionUseCase mailAttachmentRetentionUseCase) {
        return new MailAttachmentRetentionScheduler(mailAttachmentRetentionUseCase);
    }

    @Bean
    public MailMessageUseCase mailMessageUseCase(
            MailMessageRepository mailMessageRepository,
            MailAccountRepository mailAccountRepository,
            AuthorizationUseCase authorizationUseCase) {
        return new MailMessageService(
                mailMessageRepository, mailAccountRepository, authorizationUseCase);
    }

    @Bean
    public MailSyncScheduler mailSyncScheduler(MailSyncUseCase mailSyncUseCase) {
        return new MailSyncScheduler(mailSyncUseCase);
    }
}
