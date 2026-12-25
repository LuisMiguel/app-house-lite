package com.apphouse.audit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AuditLogServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final AuditLogService service = new AuditLogService(repository, CLOCK);

    @Test
    void recordsEventWithProvidedOccurredAtUnchanged() {
        Instant earlier = Instant.parse("2026-01-01T00:00:00Z");
        AuditEvent event = new AuditEvent(
                1L, AuditActions.USER_UPDATED, AuditEntityTypes.USER, 2L, 3L,
                Map.of("firstName", "Old"), Map.of("firstName", "New"), earlier);

        service.record(event);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue()).isEqualTo(event);
    }

    @Test
    void recordsEventCompletingOccurredAtFromClock() {
        AuditEvent event = new AuditEvent(
                1L, AuditActions.GROUP_CREATED, AuditEntityTypes.GROUP, 2L, 3L,
                null, Map.of("name", "Group"), null);

        service.record(event);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().occurredAt()).isEqualTo(NOW);
        assertThat(captor.getValue().action()).isEqualTo(AuditActions.GROUP_CREATED);
        assertThat(captor.getValue().previousValue()).isNull();
    }

    @Test
    void nullEventIsRejected() {
        assertThatThrownBy(() -> service.record(null))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
    }
}
