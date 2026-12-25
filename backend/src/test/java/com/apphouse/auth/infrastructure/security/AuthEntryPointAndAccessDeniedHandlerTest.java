package com.apphouse.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.web.servlet.HandlerExceptionResolver;

class AuthEntryPointAndAccessDeniedHandlerTest {

    @Test
    void entryPointDelegatesAuthenticationExceptionToAdviceResolver() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        AuthEntryPoint entryPoint = new AuthEntryPoint(resolver);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        entryPoint.commence(request, response,
                new InsufficientAuthenticationException("no session"));

        ArgumentCaptor<Exception> exception = ArgumentCaptor.forClass(Exception.class);
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                exception.capture());
        assertThat(exception.getValue()).isInstanceOf(AuthenticationException.class);
    }

    @Test
    void accessDeniedHandlerDelegatesAccessDeniedExceptionToAdviceResolver() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        AuthAccessDeniedHandler handler = new AuthAccessDeniedHandler(resolver);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("denied"));

        ArgumentCaptor<Exception> exception = ArgumentCaptor.forClass(Exception.class);
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                exception.capture());
        assertThat(exception.getValue()).isInstanceOf(AccessDeniedException.class);
        assertThat(exception.getValue().getMessage()).isEqualTo("Access denied");
    }

    @Test
    void accessDeniedHandlerPassesCsrfExceptionThroughUnwrapped() {
        HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
        AuthAccessDeniedHandler handler = new AuthAccessDeniedHandler(resolver);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        CsrfException csrfException = new CsrfException("invalid csrf token");

        handler.handle(request, response, csrfException);

        ArgumentCaptor<Exception> exception = ArgumentCaptor.forClass(Exception.class);
        verify(resolver).resolveException(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                isNull(),
                exception.capture());
        assertThat(exception.getValue()).isSameAs(csrfException);
    }
}
