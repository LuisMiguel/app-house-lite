package com.apphouse.mailfilters.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.mailfilters.domain.port.in.MailAttachmentAutoDownloadUseCase;
import org.junit.jupiter.api.Test;

class MailAttachmentDownloadSchedulerTest {

    private final MailAttachmentAutoDownloadUseCase useCase =
            mock(MailAttachmentAutoDownloadUseCase.class);
    private final MailAttachmentDownloadScheduler scheduler =
            new MailAttachmentDownloadScheduler(useCase);

    @Test
    void invokesUseCaseAndSwallowsFailures() {
        given(useCase.downloadPendingMatches()).willReturn(3);
        scheduler.downloadPendingMatches();
        verify(useCase).downloadPendingMatches();

        given(useCase.downloadPendingMatches()).willThrow(new IllegalStateException("boom"));
        assertThatCode(scheduler::downloadPendingMatches).doesNotThrowAnyException();
    }
}
