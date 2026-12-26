package com.apphouse.mailfilters.api.dto;

import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import java.time.Instant;

/**
 * Representación pública del estado de ejecución de un filtro sobre un correo, con asunto,
 * remitente y fecha del mensaje (sin cuerpo ni adjuntos).
 */
public record MailFilterExecutionResponse(
        Long filterId,
        Long messageId,
        MailFilterExecutionStatus status,
        int attempts,
        String lastError,
        Instant lastAttemptAt,
        Instant nextAttemptAt,
        Instant processedAt,
        String subject,
        String sender,
        Instant receivedAt) {
}
