package com.apphouse.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LogoutServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void publishesLogoutEventWithEmailRequestInfoAndClock() {
        AccessEventPublisher publisher = mock(AccessEventPublisher.class);
        LogoutService service = new LogoutService(publisher, CLOCK);

        service.logout("ada@gmail.com", new ClientRequestInfo("203.0.113.8", "Browser/1"));

        ArgumentCaptor<AccessEvent> captor = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(captor.capture());
        AccessEvent event = captor.getValue();
        assertThat(event.email()).isEqualTo("ada@gmail.com");
        assertThat(event.outcome()).isEqualTo(AccessEventOutcome.LOGOUT);
        assertThat(event.reason()).isNull();
        assertThat(event.occurredAt()).isEqualTo(NOW);
        assertThat(event.ip()).isEqualTo("203.0.113.8");
        assertThat(event.userAgent()).isEqualTo("Browser/1");
    }

    @Test
    void handlesNullRequestInfoAndNullEmail() {
        AccessEventPublisher publisher = mock(AccessEventPublisher.class);
        LogoutService service = new LogoutService(publisher, CLOCK);

        service.logout(null, null);

        ArgumentCaptor<AccessEvent> captor = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(captor.capture());
        assertThat(captor.getValue().email()).isNull();
        assertThat(captor.getValue().ip()).isNull();
        assertThat(captor.getValue().userAgent()).isNull();
    }

    @Test
    void publisherFailureDoesNotPreventLogout() {
        AccessEventPublisher publisher = mock(AccessEventPublisher.class);
        doThrow(new RuntimeException("log store down")).when(publisher).publish(
                org.mockito.ArgumentMatchers.any());
        LogoutService service = new LogoutService(publisher, CLOCK);

        assertThatCode(() -> service.logout("ada@gmail.com", null))
                .doesNotThrowAnyException();
        verify(publisher).publish(org.mockito.ArgumentMatchers.any());
    }
}
