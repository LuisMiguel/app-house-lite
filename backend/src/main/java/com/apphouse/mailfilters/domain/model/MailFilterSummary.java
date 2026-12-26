package com.apphouse.mailfilters.domain.model;

import java.time.Instant;

/**
 * Resumen de estado de ejecución de un filtro: fecha de la última ejecución, si hay un run en
 * curso y contadores de parejas por estado. Java puro.
 */
public record MailFilterSummary(
        Instant lastRunAt,
        boolean running,
        long pending,
        long processed,
        long error,
        long failed) {

    public MailFilterSummary {
        if (pending < 0 || processed < 0 || error < 0 || failed < 0) {
            throw new IllegalArgumentException(
                    "Mail filter summary counters must be greater than or equal to 0");
        }
    }
}
