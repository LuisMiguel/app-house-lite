package com.apphouse.mailfilters.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.apphouse.groups.domain.port.out.GroupRepository;
import com.apphouse.mailbox.domain.port.out.MailFilterUsagePort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.model.MailFilterSettings;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.domain.port.out.GroupNameLookup;
import com.apphouse.mailfilters.domain.port.out.MailFilterExecutionRepository;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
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
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailFiltersConfigurationTest {

    private final MailFiltersConfiguration configuration = new MailFiltersConfiguration();

    @Test
    void wiresMailFilterBeans() {
        MailFilterSettings settings = configuration.mailFilterSettings("10", "300", "250ms");
        assertThat(settings.minPeriodicityMinutes()).isEqualTo(10);
        assertThat(settings.regexMaxLength()).isEqualTo(300);
        assertThat(settings.regexTimeout()).isEqualTo(Duration.ofMillis(250));

        MailProcessorCatalog catalog = configuration.mailProcessorCatalog(
                List.of(processor("EXAMPLE_B"), processor("EXAMPLE_A")));
        assertThat(catalog.codes()).containsExactly("EXAMPLE_A", "EXAMPLE_B");
        assertThat(configuration.mailProcessorCatalog(List.of()).codes()).isEmpty();

        MailMatcher matcher = configuration.mailMatcher(
                mock(MailMessageRepository.class), settings);
        assertThat(matcher).isNotNull();

        MailFilterCriteriaJsonMapper criteriaMapper =
                configuration.mailFilterCriteriaJsonMapper();
        assertThat(criteriaMapper).isNotNull();
        MailFilterMapper mapper = configuration.mailFilterMapper(criteriaMapper);
        assertThat(mapper).isNotNull();

        MailFilterSpringDataRepository springRepository =
                mock(MailFilterSpringDataRepository.class);
        MailFilterRepository repository =
                configuration.mailFilterRepository(springRepository, mapper);
        assertThat(repository).isInstanceOf(MailFilterPersistenceAdapter.class);

        MailFilterRunSpringDataRepository runSpringRepository =
                mock(MailFilterRunSpringDataRepository.class);
        MailFilterRunMapper runMapper = configuration.mailFilterRunMapper();
        assertThat(runMapper).isNotNull();
        MailFilterRunRepository runRepository =
                configuration.mailFilterRunRepository(runSpringRepository, runMapper);
        assertThat(runRepository).isInstanceOf(MailFilterRunPersistenceAdapter.class);

        MailFilterExecutionSpringDataRepository executionSpringRepository =
                mock(MailFilterExecutionSpringDataRepository.class);
        MailFilterExecutionMapper executionMapper = configuration.mailFilterExecutionMapper();
        assertThat(executionMapper).isNotNull();
        MailFilterExecutionRepository executionRepository =
                configuration.mailFilterExecutionRepository(executionSpringRepository, executionMapper);
        assertThat(executionRepository).isInstanceOf(MailFilterExecutionPersistenceAdapter.class);

        MailFilterHistoryPort historyPort =
                configuration.mailFilterHistoryPort(runRepository, executionRepository);
        assertThat(historyPort).isInstanceOf(MailFilterHistoryAdapter.class);
        assertThat(historyPort.hasProcessingHistory(1L)).isFalse();
        given(runSpringRepository.existsByFilterId(2L)).willReturn(true);
        assertThat(historyPort.hasProcessingHistory(2L)).isTrue();

        given(springRepository.existsByAccountId(42L)).willReturn(true);
        MailFilterUsagePort usagePort = configuration.mailFilterUsagePort(springRepository);
        assertThat(usagePort).isInstanceOf(MailFilterUsageAdapter.class);
        assertThat(usagePort.hasFilters(42L)).isTrue();
        assertThat(usagePort.hasFilters(43L)).isFalse();

        GroupNameLookup groupNameLookup =
                configuration.groupNameLookup(mock(GroupRepository.class));
        assertThat(groupNameLookup).isInstanceOf(GroupNameLookupAdapter.class);

        assertThat(configuration.mailFilterUseCase(
                repository,
                historyPort,
                mock(com.apphouse.mailbox.domain.port.out.MailAccountRepository.class),
                groupNameLookup,
                matcher,
                catalog,
                settings,
                mock(com.apphouse.authorization.domain.port.in.AuthorizationUseCase.class),
                mock(com.apphouse.audit.domain.port.out.AuditLogRecorder.class),
                mock(com.apphouse.mailbox.domain.port.out.TokenCipher.class)))
                .isInstanceOf(com.apphouse.mailfilters.application.service.MailFilterService.class);
    }

    @Test
    void settingsBeanFailsFastNamingPropertyWithoutShowingValue() {
        assertThatThrownBy(() -> configuration.mailFilterSettings("not-int", "200", "100ms"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_MIN_PERIODICITY_MINUTES")
                .hasMessageNotContaining("not-int");
        assertThatThrownBy(() -> configuration.mailFilterSettings("5", "bad", "100ms"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_MAX_LENGTH")
                .hasMessageNotContaining("bad");
        assertThatThrownBy(() -> configuration.mailFilterSettings("5", "200", "bad"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_MAIL_FILTERS_REGEX_TIMEOUT")
                .hasMessageNotContaining("bad");
    }

    @Test
    void catalogBeanFailsFastOnDuplicateProcessorCode() {
        assertThatThrownBy(() -> configuration.mailProcessorCatalog(
                List.of(processor("EXAMPLE_A"), processor("EXAMPLE_A"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EXAMPLE_A");
    }

    private static MailProcessor processor(String code) {
        return new MailProcessor() {
            @Override
            public String getCode() {
                return code;
            }

            @Override
            public ProcessingResult process(MailProcessingContext context) {
                return ProcessingResult.success();
            }
        };
    }
}
