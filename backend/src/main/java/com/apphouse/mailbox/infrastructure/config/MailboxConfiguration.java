package com.apphouse.mailbox.infrastructure.config;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.auth.infrastructure.config.AuthSettings;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.application.service.MailAccountOAuthService;
import com.apphouse.mailbox.application.service.MailAccountService;
import com.apphouse.mailbox.domain.port.in.MailAccountOAuthUseCase;
import com.apphouse.mailbox.domain.port.in.MailAccountUseCase;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAccountUsagePort;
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
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Wiring de beans del módulo {@code mailbox} (constructor injection, sin anotaciones en dominio).
 * {@code MailboxSettings} valida las variables de Google, redirect URI, clave y TTL al arrancar.
 */
@Configuration
public class MailboxConfiguration {

    private static final Duration GOOGLE_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration GOOGLE_READ_TIMEOUT = Duration.ofSeconds(10);

    @Bean
    public MailboxSettings mailboxSettings(
            @Value("${app.mailbox.google.client-id:}") String clientId,
            @Value("${app.mailbox.google.client-secret:}") String clientSecret,
            @Value("${app.mailbox.google.redirect-uri:}") String redirectUri,
            @Value("${app.mailbox.token-encryption-key:}") String tokenEncryptionKey,
            @Value("${app.mailbox.oauth.state-ttl:10m}") String oauthStateTtl) {
        return MailboxSettings.from(
                clientId, clientSecret, redirectUri, tokenEncryptionKey, oauthStateTtl);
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
    public MailAccountRepository mailAccountRepository(
            MailAccountSpringDataRepository repository, MailAccountMapper mapper) {
        return new MailAccountPersistenceAdapter(repository, mapper);
    }

    @Bean
    public MailAccountUsagePort mailAccountUsagePort() {
        return new MailAccountUsageAdapter();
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
}
