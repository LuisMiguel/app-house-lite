package com.apphouse.audit.infrastructure.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.audit.application.service.AccessLogService;
import com.apphouse.audit.domain.model.AccessLogType;
import com.apphouse.auth.domain.model.AccessDenialReason;
import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AccessEventPublisherAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void publishesMappedEventToAccessLogService() {
        AccessLogService service = mock(AccessLogService.class);
        AccessEventPublisherAdapter adapter = new AccessEventPublisherAdapter(service);
        AccessEvent event = new AccessEvent(
                "ada@gmail.com", AccessEventOutcome.DENIED, AccessDenialReason.USER_PENDING,
                NOW, "203.0.113.5", "Agent/1.0");

        adapter.publish(event);

        verify(service).record(
                eq(AccessLogType.LOGIN_DENIED_PENDING),
                eq("ada@gmail.com"),
                eq(NOW),
                eq("203.0.113.5"),
                eq("Agent/1.0"));
    }

    @Test
    void failureIsSwallowedAndLoggedWithoutSensitiveValues(CapturedOutput output) {
        AccessLogService service = mock(AccessLogService.class);
        doThrow(new RuntimeException("database down"))
                .when(service).record(any(), any(), any(), any(), any());
        AccessEventPublisherAdapter adapter = new AccessEventPublisherAdapter(service);
        AccessEvent event = new AccessEvent(
                "secret-email@example.com", AccessEventOutcome.FAILED, null,
                NOW, "198.51.100.99", "SensitiveAgent/9.9");

        assertThatCode(() -> adapter.publish(event)).doesNotThrowAnyException();

        assertThat(output.getOut())
                .contains("Failed to persist access log event")
                .contains("type=LOGIN_FAILED")
                .contains("RuntimeException")
                .doesNotContain("secret-email@example.com")
                .doesNotContain("198.51.100.99")
                .doesNotContain("SensitiveAgent/9.9");
    }

    @Test
    void nullEventDoesNotThrow() {
        AccessLogService service = mock(AccessLogService.class);
        AccessEventPublisherAdapter adapter = new AccessEventPublisherAdapter(service);

        assertThatCode(() -> adapter.publish(null)).doesNotThrowAnyException();

        verify(service).record(AccessLogType.LOGIN_FAILED, null, null, null, null);
    }
}
