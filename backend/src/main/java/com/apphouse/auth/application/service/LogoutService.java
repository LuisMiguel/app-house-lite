package com.apphouse.auth.application.service;

import com.apphouse.auth.domain.model.AccessEvent;
import com.apphouse.auth.domain.model.AccessEventOutcome;
import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.port.in.LogoutUseCase;
import com.apphouse.auth.domain.port.out.AccessEventPublisher;
import java.time.Clock;
import java.util.Objects;

/**
 * Registra el evento de logout del usuario autenticado. Un fallo al publicar el evento nunca
 * impide el cierre de sesión (CA6).
 */
public class LogoutService implements LogoutUseCase {

    private final AccessEventPublisher accessEventPublisher;
    private final Clock clock;

    public LogoutService(AccessEventPublisher accessEventPublisher, Clock clock) {
        this.accessEventPublisher = Objects.requireNonNull(
                accessEventPublisher, "accessEventPublisher must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public void logout(String email, ClientRequestInfo requestInfo) {
        String ip = requestInfo == null ? null : requestInfo.ip();
        String userAgent = requestInfo == null ? null : requestInfo.userAgent();
        try {
            accessEventPublisher.publish(new AccessEvent(
                    email, AccessEventOutcome.LOGOUT, null, clock.instant(), ip, userAgent));
        } catch (RuntimeException ignored) {
            // Un fallo del registro de accesos no impide el logout (CA6).
        }
    }
}
