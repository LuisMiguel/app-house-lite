package com.apphouse.auth.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Traduce una denegación a {@link AccessDeniedException} que resuelve el
 * {@code @RestControllerAdvice} para devolver el {@code ErrorResponse} uniforme (403). Los fallos
 * CSRF ({@link CsrfException}) se propagan sin envolver para obtener {@code CSRF_TOKEN_INVALID}.
 */
public class AuthAccessDeniedHandler implements AccessDeniedHandler {

    private final HandlerExceptionResolver handlerExceptionResolver;

    public AuthAccessDeniedHandler(HandlerExceptionResolver handlerExceptionResolver) {
        this.handlerExceptionResolver = handlerExceptionResolver;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException) {
        if (accessDeniedException instanceof CsrfException csrfException) {
            handlerExceptionResolver.resolveException(request, response, null, csrfException);
            return;
        }
        handlerExceptionResolver.resolveException(
                request, response, null, new AccessDeniedException("Access denied"));
    }
}
