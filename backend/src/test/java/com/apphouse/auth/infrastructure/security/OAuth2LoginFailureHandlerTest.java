package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

class OAuth2LoginFailureHandlerTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void clearsContextInvalidatesSessionPublishesFailedEventAndDelegatesException() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        AccessEventPublisher publisher = mock(AccessEventPublisher.class);
        OAuth2LoginFailureHandler handler =
                new OAuth2LoginFailureHandler(resolver, publisher, CLOCK);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");
        request.addHeader("User-Agent", "TestBrowser/1.0");
        MockHttpSession session = (MockHttpSession) request.getSession(true);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("previous", null, java.util.List.of()));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthenticationException failure = new InsufficientAuthenticationException("provider failure");

        handler.onAuthenticationFailure(request, response, failure);

        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        ArgumentCaptor<AccessEvent> event = ArgumentCaptor.forClass(AccessEvent.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().email()).isNull();
        assertThat(event.getValue().outcome()).isEqualTo(AccessEventOutcome.FAILED);
        assertThat(event.getValue().reason()).isNull();
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
        assertThat(event.getValue().ip()).isEqualTo("203.0.113.10");
        assertThat(event.getValue().userAgent()).isEqualTo("TestBrowser/1.0");
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                org.mockito.ArgumentMatchers.same(failure));
    }

    @Test
    void worksWithoutExistingSession() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        AccessEventPublisher publisher = mock(AccessEventPublisher.class);
        OAuth2LoginFailureHandler handler =
                new OAuth2LoginFailureHandler(resolver, publisher, CLOCK);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthenticationException failure = new InsufficientAuthenticationException("failure");

        handler.onAuthenticationFailure(request, response, failure);

        assertThat(request.getSession(false)).isNull();
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                org.mockito.ArgumentMatchers.same(failure));
    }

    @Test
    void publisherFailureStillDelegatesAuthenticationException() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        AccessEventPublisher publisher = mock(AccessEventPublisher.class);
        org.mockito.Mockito.doThrow(new RuntimeException("log store down")).when(publisher)
                .publish(org.mockito.ArgumentMatchers.any());
        OAuth2LoginFailureHandler handler =
                new OAuth2LoginFailureHandler(resolver, publisher, CLOCK);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthenticationException failure = new InsufficientAuthenticationException("failure");

        handler.onAuthenticationFailure(request, response, failure);

        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                org.mockito.ArgumentMatchers.same(failure));
    }
}
