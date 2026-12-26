package com.apphouse.mailbox.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.auth.infrastructure.config.AuthSettings;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailbox.infrastructure.persistence.MailAccountSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailMessageSpringDataRepository;
import com.apphouse.mailbox.infrastructure.persistence.MailSyncStateSpringDataRepository;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Verifica que el arranque del módulo {@code mailbox} falla con un mensaje explícito si faltan o
 * son inválidas la clave de cifrado, la URL de retorno o la fecha de inicio de sincronización, sin
 * mostrar los valores.
 */
class MailboxStartupFailureTest {

    private static final String KEY_B64 = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    private static ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(MailboxConfiguration.class)
                .withBean(MailAccountSpringDataRepository.class,
                        () -> mock(MailAccountSpringDataRepository.class))
                .withBean(MailFilterUsagePort.class, () -> accountId -> false)
                .withBean(MailMessageSpringDataRepository.class,
                        () -> mock(MailMessageSpringDataRepository.class))
                .withBean(MailAttachmentSpringDataRepository.class,
                        () -> mock(MailAttachmentSpringDataRepository.class))
                .withBean(MailSyncStateSpringDataRepository.class,
                        () -> mock(MailSyncStateSpringDataRepository.class))
                .withBean(LockProvider.class, () -> mock(LockProvider.class))
                .withBean(JdbcTemplate.class, () -> mock(JdbcTemplate.class))
                .withBean(AuditLogRecorder.class, () -> mock(AuditLogRecorder.class))
                .withBean(AuthorizationUseCase.class, () -> mock(AuthorizationUseCase.class))
                .withBean(AuthSettings.class,
                        () -> AuthSettings.from("gmail.com", "http://localhost:4200"))
                .withPropertyValues(
                        "app.mailbox.google.client-id=client-id",
                        "app.mailbox.google.client-secret=client-secret",
                        "app.mailbox.google.redirect-uri="
                                + "http://localhost:8080/api/v1/mailbox/oauth/callback",
                        "app.mailbox.token-encryption-key=" + KEY_B64,
                        "app.mailbox.oauth.state-ttl=10m");
    }

    @Test
    void startupSucceedsWithValidConfiguration() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(MailboxSettings.class).redirectUri())
                    .isEqualTo("http://localhost:8080/api/v1/mailbox/oauth/callback");
            assertThat(context.getBean(MailboxSettings.class).syncStartDate()).isNull();
        });
    }

    @Test
    void startupFailsWhenEncryptionKeyIsMissingOrInvalid() {
        runner()
                .withPropertyValues("app.mailbox.token-encryption-key=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causeMessages(context.getStartupFailure()))
                            .anyMatch(message -> message.contains("APP_MAILBOX_TOKEN_ENCRYPTION_KEY"));
                });
        runner()
                .withPropertyValues("app.mailbox.token-encryption-key=not-base64!!")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causeMessages(context.getStartupFailure()))
                            .anyMatch(message -> message.contains("APP_MAILBOX_TOKEN_ENCRYPTION_KEY")
                                    && !message.contains("not-base64!!"));
                });
    }

    @Test
    void startupFailsWhenRedirectUriIsMissingOrInvalid() {
        runner()
                .withPropertyValues("app.mailbox.google.redirect-uri=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causeMessages(context.getStartupFailure()))
                            .anyMatch(message ->
                                    message.contains("APP_MAILBOX_OAUTH_REDIRECT_URI"));
                });
        runner()
                .withPropertyValues("app.mailbox.google.redirect-uri=relative/path")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causeMessages(context.getStartupFailure()))
                            .anyMatch(message ->
                                    message.contains("APP_MAILBOX_OAUTH_REDIRECT_URI"));
                });
    }

    @Test
    void startupFailsWhenSyncStartDateIsInvalidWithoutShowingValue() {
        runner()
                .withPropertyValues("app.mailbox.sync.start-date=not-a-date-value")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(causeMessages(context.getStartupFailure()))
                            .anyMatch(message ->
                                    message.contains("APP_MAILBOX_SYNC_START_DATE")
                                            && !message.contains("not-a-date-value"));
                });
    }

    private static List<String> causeMessages(Throwable throwable) {
        List<String> messages = new ArrayList<>();
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            messages.add(String.valueOf(current.getMessage()));
        }
        return messages;
    }
}
