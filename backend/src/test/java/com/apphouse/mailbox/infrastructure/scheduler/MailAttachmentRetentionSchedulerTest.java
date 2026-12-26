package com.apphouse.mailbox.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.mailbox.domain.port.in.MailAttachmentRetentionUseCase;
import org.junit.jupiter.api.Test;

class MailAttachmentRetentionSchedulerTest {

    private final MailAttachmentRetentionUseCase useCase =
            mock(MailAttachmentRetentionUseCase.class);
    private final MailAttachmentRetentionScheduler scheduler =
            new MailAttachmentRetentionScheduler(useCase);

    @Test
    void invokesUseCaseAndSwallowsFailures() {
        given(useCase.purgeExpired()).willReturn(2);
        scheduler.purgeExpiredAttachments();
        verify(useCase).purgeExpired();

        given(useCase.purgeExpired()).willThrow(new IllegalStateException("boom"));
        assertThatCode(scheduler::purgeExpiredAttachments).doesNotThrowAnyException();
    }
}
