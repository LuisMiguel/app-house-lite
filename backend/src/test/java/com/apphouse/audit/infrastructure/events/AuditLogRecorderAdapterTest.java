package com.apphouse.audit.infrastructure.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AuditLogRecorderAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void delegatesToWrappedRecorder() {
        AuditLogRecorder delegate = mock(AuditLogRecorder.class);
        AuditLogRecorderAdapter adapter = new AuditLogRecorderAdapter(delegate);
        AuditEvent event = new AuditEvent(
                1L, AuditActions.USER_UPDATED, AuditEntityTypes.USER, 2L, 3L,
                Map.of("firstName", "Old"), Map.of("firstName", "New"), NOW);

        adapter.record(event);

        verify(delegate).record(event);
    }

    @Test
    void failureIsSwallowedAndLoggedWithoutValues(CapturedOutput output) {
        AuditLogRecorder delegate = mock(AuditLogRecorder.class);
        doThrow(new RuntimeException("audit store down"))
                .when(delegate).record(any());
        AuditLogRecorderAdapter adapter = new AuditLogRecorderAdapter(delegate);
        AuditEvent event = new AuditEvent(
                1L, AuditActions.USER_UPDATED, AuditEntityTypes.USER, 2L, 3L,
                Map.of("secret", "old-password"), Map.of("secret", "new-password"), NOW);

        assertThatCode(() -> adapter.record(event)).doesNotThrowAnyException();

        assertThat(output.getOut())
                .contains("Failed to record audit event")
                .contains("action=USER_UPDATED")
                .contains("entityType=USER")
                .contains("RuntimeException")
                .doesNotContain("old-password")
                .doesNotContain("new-password");
    }

    @Test
    void nullEventDoesNotThrow() {
        AuditLogRecorder delegate = mock(AuditLogRecorder.class);
        doThrow(new RuntimeException("audit store down")).when(delegate).record(null);
        AuditLogRecorderAdapter adapter = new AuditLogRecorderAdapter(delegate);

        assertThatCode(() -> adapter.record(null)).doesNotThrowAnyException();

        verify(delegate).record(null);
    }
}
