package com.apphouse.audit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.audit.domain.model.PurgeResult;
import com.apphouse.audit.domain.port.out.LogRetentionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LogRetentionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final LogRetentionRepository repository = mock(LogRetentionRepository.class);

    @Test
    void purgesBeforeCutoffCalculatedInUtcMonths() {
        Instant expectedCutoff = Instant.parse("2025-12-25T10:00:00Z");
        org.mockito.Mockito.when(repository.purgeBefore(expectedCutoff))
                .thenReturn(new PurgeResult(2, 3));
        LogRetentionService service = new LogRetentionService(repository, CLOCK, 12);

        PurgeResult result = service.purge();

        assertThat(result).isEqualTo(new PurgeResult(2, 3));
        verify(repository).purgeBefore(expectedCutoff);
    }

    @Test
    void purgesWithSingleMonthRetention() {
        Instant expectedCutoff = Instant.parse("2026-11-25T10:00:00Z");
        org.mockito.Mockito.when(repository.purgeBefore(expectedCutoff))
                .thenReturn(new PurgeResult(0, 0));
        LogRetentionService service = new LogRetentionService(repository, CLOCK, 1);

        assertThat(service.purge().accessLogsDeleted()).isZero();
        verify(repository).purgeBefore(expectedCutoff);
    }

    @Test
    void rejectsNonPositiveRetentionMonths() {
        assertThatThrownBy(() -> new LogRetentionService(repository, CLOCK, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LogRetentionService(repository, CLOCK, -3))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
