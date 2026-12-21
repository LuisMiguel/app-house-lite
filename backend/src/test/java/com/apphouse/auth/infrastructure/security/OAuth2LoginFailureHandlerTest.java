package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

class OAuth2LoginFailureHandlerTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void clearsContextInvalidatesSessionAndDelegatesAuthenticationException() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        OAuth2LoginFailureHandler handler = new OAuth2LoginFailureHandler(resolver);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = (MockHttpSession) request.getSession(true);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("previous", null, java.util.List.of()));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AuthenticationException failure = new InsufficientAuthenticationException("provider failure");

        handler.onAuthenticationFailure(request, response, failure);

        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                org.mockito.ArgumentMatchers.same(failure));
    }

    @Test
    void worksWithoutExistingSession() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        OAuth2LoginFailureHandler handler = new OAuth2LoginFailureHandler(resolver);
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
}
