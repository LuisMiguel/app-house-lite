package com.apphouse.mailfilters.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.application.service.MailFilterExecutionService;
import com.apphouse.mailfilters.application.service.MailFilterRunLauncher;
import com.apphouse.mailfilters.application.service.MailFilterRunProcessor;
import com.apphouse.mailfilters.application.service.MailFilterScheduledExecutionService;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionSettings;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunAsyncExecutor;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLockPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import com.apphouse.mailfilters.infrastructure.scheduler.MailFilterExecutionScheduler;
import com.apphouse.mailfilters.infrastructure.scheduling.MailFilterRunAsyncExecutorAdapter;
import com.apphouse.mailfilters.infrastructure.scheduling.MailFilterRunLockAdapter;
import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

class MailFiltersExecutionConfigurationTest {

    private final MailFiltersConfiguration configuration = new MailFiltersConfiguration();

    @Test
    void wiresExecutionSettingsLockExecutorServicesAndScheduler() {
        MailFilterExecutionSettings defaults =
                configuration.mailFilterExecutionSettings("", " ", "");
        assertThat(defaults.maxAttempts()).isEqualTo(5);
        assertThat(defaults.retryBaseDelay())
                .isEqualTo(MailFilterExecutionSettings.DEFAULT_RETRY_BASE_DELAY);
        assertThat(defaults.retryMaxDelay())
                .isEqualTo(MailFilterExecutionSettings.DEFAULT_RETRY_MAX_DELAY);
        assertThat(configuration.mailFilterExecutionSettings("2", "1m", "10m"))
                .isEqualTo(new MailFilterExecutionSettings(
                        2, java.time.Duration.ofMinutes(1), java.time.Duration.ofMinutes(10)));

        MailFilterRunLockPort lockPort = configuration.mailFilterRunLockPort(
                mock(LockProvider.class), "30m", "0s");
        assertThat(lockPort).isInstanceOf(MailFilterRunLockAdapter.class);
        assertThat(configuration.mailFilterRunLockPort(
                mock(LockProvider.class), "", " "))
                .isInstanceOf(MailFilterRunLockAdapter.class);

        ThreadPoolTaskExecutor executor =
                configuration.mailFilterExecutionThreadPoolTaskExecutor();
        assertThat(executor.getCorePoolSize()).isEqualTo(2);
        assertThat(executor.getMaxPoolSize()).isEqualTo(2);
        assertThat(executor.getThreadNamePrefix()).isEqualTo("mail-filter-execution-");
        MailFilterRunAsyncExecutor asyncExecutor =
                configuration.mailFilterRunAsyncExecutor(executor);
        assertThat(asyncExecutor).isInstanceOf(MailFilterRunAsyncExecutorAdapter.class);

        MailFilterRepository filterRepository = mock(MailFilterRepository.class);
        MailAccountRepository accountRepository = mock(MailAccountRepository.class);
        MailFilterExecutionRepository executionRepository =
                mock(MailFilterExecutionRepository.class);
        MailFilterRunRepository runRepository = mock(MailFilterRunRepository.class);

        MailFilterRunProcessor processor = configuration.mailFilterRunProcessor(
                filterRepository,
                accountRepository,
                mock(MailMessageRepository.class),
                mock(MailAttachmentRepository.class),
                mock(MailAttachmentStoragePort.class),
                mock(MailAttachmentDownloadUseCase.class),
                mock(MailMatcher.class),
                mock(com.apphouse.mailfilters.domain.processor.MailProcessorCatalog.class),
                executionRepository,
                runRepository,
                defaults,
                mock(com.apphouse.mailbox.domain.port.out.TokenCipher.class));
        assertThat(processor).isInstanceOf(MailFilterRunProcessor.class);

        MailFilterRunLauncher launcher = configuration.mailFilterRunLauncher(
                runRepository, lockPort, asyncExecutor, processor);
        assertThat(launcher).isInstanceOf(MailFilterRunLauncher.class);

        assertThat(configuration.mailFilterExecutionUseCase(
                filterRepository,
                accountRepository,
                executionRepository,
                runRepository,
                launcher,
                mock(AuthorizationUseCase.class),
                mock(AuditLogRecorder.class)))
                .isInstanceOf(MailFilterExecutionService.class);
        var scheduled = configuration.mailFilterScheduledExecutionUseCase(
                filterRepository, accountRepository, runRepository, launcher);
        assertThat(scheduled).isInstanceOf(MailFilterScheduledExecutionService.class);
        assertThat(configuration.mailFilterExecutionScheduler(scheduled))
                .isInstanceOf(MailFilterExecutionScheduler.class);
    }

    @Test
    void settingsFailFastNamingPropertyWithoutShowingValue() {
        assertThatThrownBy(() -> configuration.mailFilterExecutionSettings("bad", "5m", "24h"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_MAX_ATTEMPTS")
                .hasMessageNotContaining("bad");
        assertThatThrownBy(() -> configuration.mailFilterExecutionSettings("5", "bad", "24h"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_BASE_DELAY")
                .hasMessageNotContaining("bad");
        assertThatThrownBy(() -> configuration.mailFilterExecutionSettings("5", "5m", "bad"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_EXECUTION_RETRY_MAX_DELAY")
                .hasMessageNotContaining("bad");
    }

    @Test
    void lockPropertiesUseDefaultsAndRejectInvalidDurationsNamingVariables() {
        assertThatThrownBy(() -> configuration.mailFilterRunLockPort(
                mock(LockProvider.class), "abc", "0s"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_MOST_FOR")
                .hasMessageNotContaining("abc");
        assertThatThrownBy(() -> configuration.mailFilterRunLockPort(
                mock(LockProvider.class), "30m", "abc"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_LEAST_FOR")
                .hasMessageNotContaining("abc");
        assertThatThrownBy(() -> configuration.mailFilterRunLockPort(
                mock(LockProvider.class), "0s", "0s"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_MOST_FOR");
        assertThatThrownBy(() -> configuration.mailFilterRunLockPort(
                mock(LockProvider.class), "30m", "-PT1S"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_LEAST_FOR");
    }
}
