package com.apphouse.mailfilters.domain.model;

import java.time.Instant;

/**
 * Vista de la ejecución de un filtro sobre un correo con metadatos del mensaje (asunto, remitente
 * y fecha), sin cuerpo ni adjuntos. Java puro.
 */
public record MailFilterExecutionView(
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

    public MailFilterExecutionView {
        if (messageId == null) {
            throw new IllegalArgumentException("Mail filter execution view messageId is required");
        }
        if (status == null) {
            throw new IllegalArgumentException("Mail filter execution view status is required");
        }
        if (attempts < 0) {
            throw new IllegalArgumentException(
                    "Mail filter execution view attempts must be greater than or equal to 0");
        }
    }
}
