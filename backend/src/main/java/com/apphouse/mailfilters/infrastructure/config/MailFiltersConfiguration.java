package com.apphouse.mailfilters.infrastructure.config;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.application.service.MailAttachmentAutoDownloadService;
import com.apphouse.mailfilters.application.service.MailFilterService;
import com.apphouse.mailfilters.domain.model.MailFilterSettings;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.mailfilters.domain.port.in.MailAttachmentAutoDownloadUseCase;
import com.apphouse.mailfilters.domain.port.in.MailFilterUseCase;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterRunRepository;
import com.apphouse.mailfilters.domain.service.MailMatcher;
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
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring de beans del módulo {@code mailfilters} (constructor injection, sin anotaciones en
 * dominio). {@code MailFilterSettings} valida al arrancar la periodicidad mínima y los límites de
 * evaluación de expresiones regulares.
 */
@Configuration
public class MailFiltersConfiguration {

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
    public MailFilterUseCase mailFilterUseCase(
            MailFilterRepository mailFilterRepository,
            MailFilterHistoryPort mailFilterHistoryPort,
            MailAccountRepository mailAccountRepository,
            MailMatcher mailMatcher,
            MailProcessorCatalog mailProcessorCatalog,
            MailFilterSettings mailFilterSettings,
            AuthorizationUseCase authorizationUseCase,
            AuditLogRecorder auditLogRecorder) {
        return new MailFilterService(
                mailFilterRepository,
                mailFilterHistoryPort,
                mailAccountRepository,
                mailMatcher,
                mailProcessorCatalog,
                mailFilterSettings,
                authorizationUseCase,
                auditLogRecorder,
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
}
