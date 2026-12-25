package com.apphouse.mailbox.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Resumen de un mensaje de Gmail con metadatos, remitente, destinatarios y árbol de partes.
 */
public record MailMessageSummary(
        String messageId,
        String threadId,
        String subject,
        String sender,
        List<String> recipients,
        Instant receivedAt,
        String snippet,
        boolean hasAttachments,
        List<MailMessagePart> parts) {

    public MailMessageSummary {
        recipients = recipients == null ? List.of() : List.copyOf(recipients);
        parts = parts == null ? List.of() : List.copyOf(parts);
    }
}
