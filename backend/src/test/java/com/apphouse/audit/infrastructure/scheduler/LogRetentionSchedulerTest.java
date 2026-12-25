package com.apphouse.audit.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.audit.domain.model.PurgeResult;
import com.apphouse.audit.domain.port.in.LogRetentionUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class LogRetentionSchedulerTest {

    @Test
    void runsPurgeAndLogsCounts(CapturedOutput output) {
        LogRetentionUseCase useCase = mock(LogRetentionUseCase.class);
        when(useCase.purge()).thenReturn(new PurgeResult(3, 4));
        LogRetentionScheduler scheduler = new LogRetentionScheduler(useCase);

        scheduler.purgeExpiredLogs();

        verify(useCase).purge();
        assertThat(output.getOut())
                .contains("Log retention purge completed")
                .contains("accessLogsDeleted=3")
                .contains("auditLogsDeleted=4");
    }

    @Test
    void swallowsAndLogsFailuresWithoutSensitiveDetails(CapturedOutput output) {
        LogRetentionUseCase useCase = mock(LogRetentionUseCase.class);
        when(useCase.purge()).thenThrow(new RuntimeException("db error"));
        LogRetentionScheduler scheduler = new LogRetentionScheduler(useCase);

        assertThatCode(scheduler::purgeExpiredLogs).doesNotThrowAnyException();

        assertThat(output.getOut())
                .contains("Log retention purge failed")
                .contains("RuntimeException");
    }
}
