package com.apphouse.auth.infrastructure.security;

import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

/**
 * Convierte los fallos del proveedor o del flujo OAuth2 en una redirección fija al frontend con
 * {@code error=ERROR}, sin dejar sesión válida ni exponer detalles. Publica el evento
 * {@code LOGIN_FAILED} con IP y user agent; un fallo del publicador no impide la redirección.
 */
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final AccessEventPublisher accessEventPublisher;
    private final Clock clock;
    private final FrontendRedirects frontendRedirects;

    public OAuth2LoginFailureHandler(
            AccessEventPublisher accessEventPublisher,
            Clock clock,
            FrontendRedirects frontendRedirects) {
        this.accessEventPublisher = accessEventPublisher;
        this.clock = clock;
        this.frontendRedirects = frontendRedirects;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception)
            throws IOException {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SessionCookie.expire(request, response);
        try {
            accessEventPublisher.publish(new AccessEvent(
                    null,
                    AccessEventOutcome.FAILED,
                    null,
                    clock.instant(),
                    request.getRemoteAddr(),
                    request.getHeader("User-Agent")));
        } catch (RuntimeException ignored) {
            // Un fallo del registro de accesos no impide redirigir al frontend.
        }
        response.sendRedirect(frontendRedirects.errorUrl());
    }
}
