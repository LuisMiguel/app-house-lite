package com.apphouse.mailfilters.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;

import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessingContext;
import com.apphouse.mailfilters.domain.processor.MailProcessor;
import com.apphouse.mailfilters.domain.processor.ProcessingResult;
import com.apphouse.mailfilters.infrastructure.persistence.MailFilterSpringDataRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Comprueba que dos procesadores con el mismo código detienen el arranque de Spring al construir
 * el catálogo de {@link MailFiltersConfiguration}.
 */
class DuplicateProcessorStartupTest {

    @Test
    void startupFailsWhenTwoProcessorBeansShareCode() {
        Throwable thrown = catchThrowable(() -> new SpringApplicationBuilder(
                MailFiltersConfiguration.class, DuplicateProcessorsConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "spring.main.banner-mode=off",
                        "app.mail-filters.min-periodicity-minutes=5",
                        "app.mail-filters.regex.max-length=200",
                        "app.mail-filters.regex.timeout=100ms")
                .initializers(context -> {
                    context.getBeanFactory().registerSingleton(
                            "mailMessageRepository", mock(MailMessageRepository.class));
                    context.getBeanFactory().registerSingleton(
                            "mailFilterSpringDataRepository",
                            mock(MailFilterSpringDataRepository.class));
                    context.getBeanFactory().registerSingleton(
                            "mailAccountRepository", mock(MailAccountRepository.class));
                    context.getBeanFactory().registerSingleton(
                            "authorizationUseCase", mock(AuthorizationUseCase.class));
                    context.getBeanFactory().registerSingleton(
                            "auditLogRecorder", mock(AuditLogRecorder.class));
                })
                .run());

        assertThat(thrown).isNotNull();
        assertThat(causeMessages(thrown))
                .anyMatch(message -> message.contains("EXAMPLE_DUPLICATE"));
    }

    private static List<String> causeMessages(Throwable throwable) {
        List<String> messages = new ArrayList<>();
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            messages.add(String.valueOf(current.getMessage()));
        }
        return messages;
    }

    @Configuration
    static class DuplicateProcessorsConfiguration {

        @Bean
        MailProcessor firstDuplicateProcessor() {
            return processor("EXAMPLE_DUPLICATE");
        }

        @Bean
        MailProcessor secondDuplicateProcessor() {
            return processor("EXAMPLE_DUPLICATE");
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
}
