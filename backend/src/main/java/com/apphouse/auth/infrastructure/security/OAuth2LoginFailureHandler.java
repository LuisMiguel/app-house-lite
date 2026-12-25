package com.apphouse.auth.infrastructure.security;

import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Convierte los fallos del proveedor o del flujo OAuth2 en el 401 uniforme del
 * {@code @RestControllerAdvice}, sin dejar sesión válida ni exponer detalles. Publica el evento
 * {@code LOGIN_FAILED} con IP y user agent; un fallo del publicador no impide el 401.
 */
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final HandlerExceptionResolver handlerExceptionResolver;
    private final AccessEventPublisher accessEventPublisher;
    private final Clock clock;

    public OAuth2LoginFailureHandler(
            HandlerExceptionResolver handlerExceptionResolver,
            AccessEventPublisher accessEventPublisher,
            Clock clock) {
        this.handlerExceptionResolver = handlerExceptionResolver;
        this.accessEventPublisher = accessEventPublisher;
        this.clock = clock;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        try {
            accessEventPublisher.publish(new AccessEvent(
                    null,
                    AccessEventOutcome.FAILED,
                    null,
                    clock.instant(),
                    request.getRemoteAddr(),
                    request.getHeader("User-Agent")));
        } catch (RuntimeException ignored) {
            // Un fallo del registro de accesos no impide responder el 401 uniforme (CA6).
        }
        handlerExceptionResolver.resolveException(request, response, null, exception);
    }
}
