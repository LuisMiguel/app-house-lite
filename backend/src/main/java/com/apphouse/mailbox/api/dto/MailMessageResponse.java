package com.apphouse.mailbox.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Metadatos de un correo sincronizado expuestos por la API, sin identificadores internos de Gmail.
 */
public record MailMessageResponse(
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

    public MailMessageResponse {
        recipients = recipients == null ? List.of() : List.copyOf(recipients);
    }
}
