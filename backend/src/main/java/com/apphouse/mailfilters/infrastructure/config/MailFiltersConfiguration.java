package com.apphouse.mailfilters.infrastructure.config;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailAttachmentRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailfilters.application.service.MailAttachmentAutoDownloadService;
import com.apphouse.mailfilters.application.service.MailFilterExecutionService;
import com.apphouse.mailfilters.application.service.MailFilterRunLauncher;
import com.apphouse.mailfilters.application.service.MailFilterRunProcessor;
import com.apphouse.mailfilters.application.service.MailFilterScheduledExecutionService;
import com.apphouse.mailfilters.application.service.MailFilterService;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionSettings;
import com.apphouse.mailfilters.domain.model.MailFilterSettings;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.mailfilters.domain.port.in.MailAttachmentAutoDownloadUseCase;
import com.apphouse.mailfilters.domain.port.in.MailFilterExecutionUseCase;
import com.apphouse.mailfilters.domain.port.in.MailFilterScheduledExecutionUseCase;
import com.apphouse.mailfilters.domain.port.in.MailFilterUseCase;
import com.apphouse.mailfilters.domain.port.out.GroupNameLookup;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunAsyncExecutor;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunLockPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import com.apphouse.mailfilters.infrastructure.persistence.GroupNameLookupAdapter;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterCriteriaJsonMapper;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterExecutionMapper;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterExecutionPersistenceAdapter;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterExecutionSpringDataRepository;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterHistoryAdapter;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterMapper;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterPersistenceAdapter;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterRunMapper;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterRunPersistenceAdapter;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterRunSpringDataRepository;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterSpringDataRepository;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterUsageAdapter;
import com.apphouse.mailfilters.infrastructure.scheduler.MailAttachmentDownloadScheduler;
import com.apphouse.mailfilters.infrastructure.scheduler.MailFilterExecutionScheduler;
import com.apphouse.mailfilters.infrastructure.scheduling.MailFilterRunAsyncExecutorAdapter;
import com.apphouse.mailfilters.infrastructure.scheduling.MailFilterRunLockAdapter;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.javacrumbs.shedlock.core.LockProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Wiring de beans del módulo {@code mailfilters} (constructor injection, sin anotaciones en
 * dominio). {@code MailFilterSettings} valida al arrancar la periodicidad mínima y los límites de
 * evaluación de expresiones regulares.
 */
@Configuration
public class MailFiltersConfiguration {

    private static final int MAIL_FILTER_EXECUTION_CORE_POOL_SIZE = 2;
    private static final int MAIL_FILTER_EXECUTION_MAX_POOL_SIZE = 2;
    private static final int MAIL_FILTER_EXECUTION_QUEUE_CAPACITY = 50;
    private static final Pattern SHORT_DURATION =
            Pattern.compile("^(\\d+)(ms|s|m|h|d)$");

    @Bean
    public MailFilterSettings mailFilterSettings(
            @Value("${app.mail-filters.min-periodicity-minutes:5}")
                    String rawMinPeriodicityMinutes,
            @Value("${app.mail-filters.regex.max-length:200}")
                    String rawRegexMaxLength,
            @Value("${app.mail-filters.regex.timeout:100ms}")
                    String rawRegexTimeout) {
        return MailFilterSettings.from(
                rawMinPeriodicityMinutes, rawRegexMaxLength, rawRegexTimeout);
    }

    @Bean
    public MailProcessorCatalog mailProcessorCatalog(List<MailProcessor> processors) {
        return new MailProcessorCatalog(processors);
    }

    @Bean
    public MailMatcher mailMatcher(
            MailMessageRepository mailMessageRepository, MailFilterSettings mailFilterSettings) {
        return new MailMatcher(mailMessageRepository, mailFilterSettings);
    }

    @Bean
    public MailFilterCriteriaJsonMapper mailFilterCriteriaJsonMapper() {
        return new MailFilterCriteriaJsonMapper();
    }

    @Bean
    public MailFilterMapper mailFilterMapper(
            MailFilterCriteriaJsonMapper mailFilterCriteriaJsonMapper) {
        return new MailFilterMapper(mailFilterCriteriaJsonMapper);
    }

    @Bean
    public MailFilterRepository mailFilterRepository(
            MailFilterSpringDataRepository repository, MailFilterMapper mapper) {
        return new MailFilterPersistenceAdapter(repository, mapper);
    }

    @Bean
    public MailFilterRunMapper mailFilterRunMapper() {
        return new MailFilterRunMapper();
    }

    @Bean
    public MailFilterRunRepository mailFilterRunRepository(
            MailFilterRunSpringDataRepository repository, MailFilterRunMapper mapper) {
        return new MailFilterRunPersistenceAdapter(repository, mapper);
    }

    @Bean
    public MailFilterExecutionMapper mailFilterExecutionMapper() {
        return new MailFilterExecutionMapper();
    }

    @Bean
    public MailFilterExecutionRepository mailFilterExecutionRepository(
            MailFilterExecutionSpringDataRepository repository,
            MailFilterExecutionMapper mapper) {
        return new MailFilterExecutionPersistenceAdapter(repository, mapper);
    }

    @Bean
    public MailFilterHistoryPort mailFilterHistoryPort(
            MailFilterRunRepository mailFilterRunRepository,
            MailFilterExecutionRepository mailFilterExecutionRepository) {
        return new MailFilterHistoryAdapter(
                mailFilterRunRepository, mailFilterExecutionRepository);
    }

    @Bean
    public MailFilterUsagePort mailFilterUsagePort(MailFilterSpringDataRepository repository) {
        return new MailFilterUsageAdapter(repository);
    }

    @Bean
    public GroupNameLookup groupNameLookup(GroupRepository groupRepository) {
        return new GroupNameLookupAdapter(groupRepository);
    }

    @Bean
    public MailFilterUseCase mailFilterUseCase(
            MailFilterRepository mailFilterRepository,
            MailFilterHistoryPort mailFilterHistoryPort,
            MailAccountRepository mailAccountRepository,
            GroupNameLookup groupNameLookup,
            MailMatcher mailMatcher,
            MailProcessorCatalog mailProcessorCatalog,
            MailFilterSettings mailFilterSettings,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder,
            TokenCipher tokenCipher) {
        return new MailFilterService(
                mailFilterRepository,
                mailFilterHistoryPort,
                mailAccountRepository,
                groupNameLookup,
                mailMatcher,
                mailProcessorCatalog,
                mailFilterSettings,
                authorizationUseCase,
                auditLogRecorder,
                tokenCipher,
                Clock.systemUTC());
    }

    @Bean
    public MailAttachmentAutoDownloadUseCase mailAttachmentAutoDownloadUseCase(
            MailAccountRepository mailAccountRepository,
            MailFilterRepository mailFilterRepository,
            MailMatcher mailMatcher,
            MailMessageRepository mailMessageRepository,
            MailAttachmentLockPort mailAttachmentLockPort,
            MailAttachmentDownloadUseCase mailAttachmentDownloadUseCase) {
        return new MailAttachmentAutoDownloadService(
                mailAccountRepository,
                mailFilterRepository,
                mailMatcher,
                mailMessageRepository,
                mailAttachmentLockPort,
                mailAttachmentDownloadUseCase);
    }

    @Bean
    public MailAttachmentDownloadScheduler mailAttachmentDownloadScheduler(
            MailAttachmentAutoDownloadUseCase mailAttachmentAutoDownloadUseCase) {
        return new MailAttachmentDownloadScheduler(mailAttachmentAutoDownloadUseCase);
    }

    @Bean
    public MailFilterExecutionSettings mailFilterExecutionSettings(
            @Value("${app.mail-filters.execution.max-attempts:5}") String rawMaxAttempts,
            @Value("${app.mail-filters.execution.retry-base-delay:5m}")
                    String rawRetryBaseDelay,
            @Value("${app.mail-filters.execution.retry-max-delay:24h}")
                    String rawRetryMaxDelay) {
        return MailFilterExecutionSettings.from(
                rawMaxAttempts, rawRetryBaseDelay, rawRetryMaxDelay);
    }

    @Bean
    public MailFilterRunLockPort mailFilterRunLockPort(
            LockProvider lockProvider,
            @Value("${app.scheduling.mail-filter-run.lock-at-most-for:30m}")
                    String lockAtMostForRaw,
            @Value("${app.scheduling.mail-filter-run.lock-at-least-for:0s}")
                    String lockAtLeastForRaw) {
        Duration lockAtMostFor = parseDurationProperty(
                lockAtMostForRaw,
                "30m",
                "app.scheduling.mail-filter-run.lock-at-most-for "
                        + "(APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_MOST_FOR)");
        if (lockAtMostFor.isZero() || lockAtMostFor.isNegative()) {
            throw new IllegalStateException(
                    "app.scheduling.mail-filter-run.lock-at-most-for "
                            + "(APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_MOST_FOR) "
                            + "must be a positive duration");
        }
        Duration lockAtLeastFor = parseDurationProperty(
                lockAtLeastForRaw,
                "0s",
                "app.scheduling.mail-filter-run.lock-at-least-for "
                        + "(APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_LEAST_FOR)");
        if (lockAtLeastFor.isNegative()) {
            throw new IllegalStateException(
                    "app.scheduling.mail-filter-run.lock-at-least-for "
                            + "(APP_SCHEDULING_MAIL_FILTER_RUN_LOCK_AT_LEAST_FOR) "
                            + "must be a non-negative duration");
        }
        return new MailFilterRunLockAdapter(lockProvider, lockAtMostFor, lockAtLeastFor);
    }

    @Bean(name = "mailFilterExecutionThreadPoolTaskExecutor")
    public ThreadPoolTaskExecutor mailFilterExecutionThreadPoolTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(MAIL_FILTER_EXECUTION_CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAIL_FILTER_EXECUTION_MAX_POOL_SIZE);
        executor.setQueueCapacity(MAIL_FILTER_EXECUTION_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("mail-filter-execution-");
        return executor;
    }

    @Bean
    public MailFilterRunAsyncExecutor mailFilterRunAsyncExecutor(
            @Qualifier("mailFilterExecutionThreadPoolTaskExecutor")
                    ThreadPoolTaskExecutor executor) {
        return new MailFilterRunAsyncExecutorAdapter(executor);
    }

    @Bean
    public MailFilterRunProcessor mailFilterRunProcessor(
            MailFilterRepository mailFilterRepository,
            MailAccountRepository mailAccountRepository,
            MailMessageRepository mailMessageRepository,
            MailAttachmentRepository mailAttachmentRepository,
            MailAttachmentStoragePort mailAttachmentStoragePort,
            MailAttachmentDownloadUseCase mailAttachmentDownloadUseCase,
            MailMatcher mailMatcher,
            MailProcessorCatalog mailProcessorCatalog,
            MailFilterExecutionRepository mailFilterExecutionRepository,
            MailFilterRunRepository mailFilterRunRepository,
            MailFilterExecutionSettings mailFilterExecutionSettings,
            TokenCipher tokenCipher) {
        return new MailFilterRunProcessor(
                mailFilterRepository,
                mailAccountRepository,
                mailMessageRepository,
                mailAttachmentRepository,
                mailAttachmentStoragePort,
                mailAttachmentDownloadUseCase,
                mailMatcher,
                mailProcessorCatalog,
                mailFilterExecutionRepository,
                mailFilterRunRepository,
                mailFilterExecutionSettings,
                tokenCipher,
                Clock.systemUTC());
    }

    @Bean
    public MailFilterRunLauncher mailFilterRunLauncher(
            MailFilterRunRepository mailFilterRunRepository,
            MailFilterRunLockPort mailFilterRunLockPort,
            MailFilterRunAsyncExecutor mailFilterRunAsyncExecutor,
            MailFilterRunProcessor mailFilterRunProcessor) {
        return new MailFilterRunLauncher(
                mailFilterRunRepository,
                mailFilterRunLockPort,
                mailFilterRunAsyncExecutor,
                mailFilterRunProcessor,
                Clock.systemUTC());
    }

    @Bean
    public MailFilterExecutionUseCase mailFilterExecutionUseCase(
            MailFilterRepository mailFilterRepository,
            MailAccountRepository mailAccountRepository,
            MailFilterExecutionRepository mailFilterExecutionRepository,
            MailFilterRunRepository mailFilterRunRepository,
            MailFilterRunLauncher mailFilterRunLauncher,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder) {
        return new MailFilterExecutionService(
                mailFilterRepository,
                mailAccountRepository,
                mailFilterExecutionRepository,
                mailFilterRunRepository,
                mailFilterRunLauncher,
                authorizationUseCase,
                auditLogRecorder,
                Clock.systemUTC());
    }

    @Bean
    public MailFilterScheduledExecutionUseCase mailFilterScheduledExecutionUseCase(
            MailFilterRepository mailFilterRepository,
            MailAccountRepository mailAccountRepository,
            MailFilterRunRepository mailFilterRunRepository,
            MailFilterRunLauncher mailFilterRunLauncher) {
        return new MailFilterScheduledExecutionService(
                mailFilterRepository,
                mailAccountRepository,
                mailFilterRunRepository,
                mailFilterRunLauncher,
                Clock.systemUTC());
    }

    @Bean
    public MailFilterExecutionScheduler mailFilterExecutionScheduler(
            MailFilterScheduledExecutionUseCase mailFilterScheduledExecutionUseCase) {
        return new MailFilterExecutionScheduler(mailFilterScheduledExecutionUseCase);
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
}
