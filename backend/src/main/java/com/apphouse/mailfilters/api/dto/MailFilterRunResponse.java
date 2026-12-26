package com.apphouse.mailfilters.api.dto;

import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import java.time.Instant;

/**
 * Representación pública de una ejecución (run) de un filtro de correo. Mientras está en curso
 * {@code finishedAt} y {@code result} son nulos.
 */
public record MailFilterRunResponse(
        Long id,
        Long filterId,
        Instant startedAt,
        Instant finishedAt,
        MailFilterRunTrigger trigger,
        Long actorId,
        int processedCount,
        int errorCount,
        MailFilterRunResult result) {
}
