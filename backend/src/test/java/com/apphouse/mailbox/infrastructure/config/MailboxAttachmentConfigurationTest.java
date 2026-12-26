package com.apphouse.mailbox.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.application.service.MailAttachmentDownloadService;
import com.apphouse.mailbox.application.service.MailAttachmentRetentionService;
import com.apphouse.mailbox.application.service.MailboxAccessTokenProvider;
import com.apphouse.mailbox.domain.model.MailAttachmentSettings;
import com.apphouse.mailbox.domain.port.out.GoogleOAuthPort;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentMapper;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentPersistenceAdapter;
import com.apphouse.mailbox.infrastructure.persistence.MailAttachmentSpringDataRepository;
import com.apphouse.mailbox.infrastructure.scheduler.MailAttachmentRetentionScheduler;
import com.apphouse.mailbox.infrastructure.scheduling.MailAttachmentLockAdapter;
import com.apphouse.mailbox.infrastructure.storage.FileSystemMailAttachmentStorage;
import java.nio.file.Path;
import java.time.Duration;
import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

class MailboxAttachmentConfigurationTest {

    private final MailboxConfiguration configuration = new MailboxConfiguration();

    @TempDir
    Path baseDir;

    @Test
    void wiresAttachmentInfrastructureAndUseCases() {
        MailAttachmentSettings settings =
                configuration.mailAttachmentSettings("", "", "");
        assertThat(settings.maxSizeBytes())
                .isEqualTo(MailAttachmentSettings.DEFAULT_MAX_SIZE_BYTES);
        assertThat(settings.downloadTimeout())
                .isEqualTo(MailAttachmentSettings.DEFAULT_DOWNLOAD_TIMEOUT);
        assertThat(settings.retentionDays())
                .isEqualTo(MailAttachmentSettings.DEFAULT_RETENTION_DAYS);

        assertThat(configuration.mailAttachmentRepository(
                mock(MailAttachmentSpringDataRepository.class),
                new MailAttachmentMapper()))
                .isInstanceOf(MailAttachmentPersistenceAdapter.class);
        assertThat(configuration.mailAttachmentStoragePort(baseDir.toString()))
                .isInstanceOf(FileSystemMailAttachmentStorage.class);
        assertThatThrownBy(() -> configuration.mailAttachmentStoragePort(" "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_ATTACHMENTS_BASE_DIR");
        assertThat(configuration.mailboxAccessTokenProvider(
                mock(TokenCipher.class), mock(GoogleOAuthPort.class)))
                .isInstanceOf(MailboxAccessTokenProvider.class);
        assertThat(configuration.mailAttachmentLockPort(
                mock(LockProvider.class), settings, "30m", "0s"))
                .isInstanceOf(MailAttachmentLockAdapter.class);

        ThreadPoolTaskExecutor executor =
                configuration.attachmentDownloadThreadPoolTaskExecutor();
        executor.initialize();
        try {
            assertThat(configuration.mailAttachmentDownloadUseCase(
                    configuration.mailAttachmentRepository(
                            mock(MailAttachmentSpringDataRepository.class),
                            new MailAttachmentMapper()),
                    mock(MailAccountRepository.class),
                    mock(MailMessageRepository.class),
                    mock(MailboxGateway.class),
                    configuration.mailboxAccessTokenProvider(
                            mock(TokenCipher.class), mock(GoogleOAuthPort.class)),
                    configuration.mailAttachmentStoragePort(baseDir.toString()),
                    configuration.mailAttachmentLockPort(
                            mock(LockProvider.class), settings, "30m", "0s"),
                    settings,
                    mock(AuthorizationUseCase.class),
                    mock(AuditLogRecorder.class),
                    executor))
                    .isInstanceOf(MailAttachmentDownloadService.class);
            assertThat(configuration.mailAttachmentRetentionUseCase(
                    configuration.mailAttachmentRepository(
                            mock(MailAttachmentSpringDataRepository.class),
                            new MailAttachmentMapper()),
                    configuration.mailAttachmentStoragePort(baseDir.toString()),
                    configuration.mailAttachmentLockPort(
                            mock(LockProvider.class), settings, "30m", "0s"),
                    settings))
                    .isInstanceOf(MailAttachmentRetentionService.class);
            assertThat(configuration.mailAttachmentRetentionScheduler(
                    configuration.mailAttachmentRetentionUseCase(
                            configuration.mailAttachmentRepository(
                                    mock(MailAttachmentSpringDataRepository.class),
                                    new MailAttachmentMapper()),
                            configuration.mailAttachmentStoragePort(baseDir.toString()),
                            configuration.mailAttachmentLockPort(
                                    mock(LockProvider.class), settings, "30m", "0s"),
                            settings)))
                    .isInstanceOf(MailAttachmentRetentionScheduler.class);
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void attachmentSettingsAndDurationPropertiesFailFastWithoutShowingValue() {
        assertThatThrownBy(() -> configuration.mailAttachmentSettings("0", "", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_ATTACHMENTS_MAX_SIZE_BYTES");
        assertThatThrownBy(() -> configuration.mailAttachmentSettings("1", "bad", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_ATTACHMENTS_DOWNLOAD_TIMEOUT")
                .hasMessageNotContaining("bad");
        assertThatThrownBy(() -> configuration.mailAttachmentSettings("1", "30s", "0"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAILBOX_ATTACHMENTS_RETENTION_DAYS");

        MailAttachmentSettings settings = configuration.mailAttachmentSettings("", "", "");
        assertThatThrownBy(() -> configuration.mailAttachmentLockPort(
                mock(LockProvider.class), settings, "bad", "0s"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_ATTACHMENT_DOWNLOAD_LOCK_AT_MOST_FOR");
        assertThatThrownBy(() -> configuration.mailAttachmentLockPort(
                mock(LockProvider.class), settings, "30m", "bad"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_ATTACHMENT_DOWNLOAD_LOCK_AT_LEAST_FOR");
        assertThat(configuration.mailAttachmentLockPort(
                mock(LockProvider.class), settings, "", ""))
                .isInstanceOf(MailAttachmentLockAdapter.class);
        assertThat(settings.downloadTimeout()).isEqualTo(Duration.ofSeconds(30));
    }
}
