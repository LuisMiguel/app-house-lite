package com.apphouse.mailfilters.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Metadatos de un correo que coincide con un filtro, sin identificadores internos de Gmail.
 */
public record MailFilterMatchMessageResponse(
        Long id,
        Long accountId,
        String threadId,
        String sender,
        List<String> recipients,
        String subject,
        Instant receivedAt,
        Instant readAt,
        boolean hasAttachments,
        String snippet) {

    public MailFilterMatchMessageResponse {
        recipients = recipients == null ? List.of() : List.copyOf(recipients);
    }
}
