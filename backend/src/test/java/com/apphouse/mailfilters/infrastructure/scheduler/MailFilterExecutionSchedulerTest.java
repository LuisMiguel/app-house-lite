package com.apphouse.mailfilters.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.mailfilters.domain.port.in.MailFilterScheduledExecutionUseCase;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

class MailFilterExecutionSchedulerTest {

    private final MailFilterScheduledExecutionUseCase useCase =
            mock(MailFilterScheduledExecutionUseCase.class);
    private final MailFilterExecutionScheduler scheduler =
            new MailFilterExecutionScheduler(useCase);

    @Test
    void invokesUseCaseAndSwallowsFailures() {
        given(useCase.runDueFilters()).willReturn(2);
        scheduler.runDueFilters();
        verify(useCase).runDueFilters();

        given(useCase.runDueFilters()).willThrow(new IllegalStateException("boom"));
        assertThatCode(scheduler::runDueFilters).doesNotThrowAnyException();
    }

    @Test
    void declaresConfigurableCronAndUtcZone() throws Exception {
        Method method = MailFilterExecutionScheduler.class.getMethod("runDueFilters");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);
        assertThat(scheduled.cron()).isEqualTo("${app.mail-filters.execution.poll-cron:0 * * * * *}");
        assertThat(scheduled.zone()).isEqualTo("UTC");
    }
}
