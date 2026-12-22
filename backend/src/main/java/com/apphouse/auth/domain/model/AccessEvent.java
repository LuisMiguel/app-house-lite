package com.apphouse.auth.domain.model;

import java.time.Instant;

/**
 * Evento de acceso emitido por el dominio auth. {@code reason} es nulo en los accesos
 * correctos y contiene el motivo interno en los denegados.
 */
public record AccessEvent(
        String email,
        AccessEventOutcome outcome,
        AccessDenialReason reason,
        Instant occurredAt) {
}
