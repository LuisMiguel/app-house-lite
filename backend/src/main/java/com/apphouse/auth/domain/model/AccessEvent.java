package com.apphouse.auth.domain.model;

import java.time.Instant;

/**
 * Evento de acceso emitido por el dominio auth. {@code reason} es nulo en los accesos
 * correctos, en los fallos del proveedor y en el logout; contiene el motivo interno en los
 * denegados. {@code ip} y {@code userAgent} proceden de la petición HTTP.
 */
public record AccessEvent(
        String email,
        AccessEventOutcome outcome,
        AccessDenialReason reason,
        Instant occurredAt,
        String ip,
        String userAgent) {
}
