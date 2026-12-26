package com.apphouse.mailfilters.api.dto;

import java.time.Instant;

/**
 * Resumen del estado de ejecución de un filtro de correo: última ejecución, run en curso y
 * contadores por estado de las parejas filtro-correo.
 */
public record MailFilterSummaryResponse(
        Instant lastRunAt,
        boolean running,
        long pending,
        long processed,
        long error,
        long failed) {
}
