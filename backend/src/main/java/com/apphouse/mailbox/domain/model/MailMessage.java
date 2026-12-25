package com.apphouse.mailbox.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Mensaje de Gmail con metadatos, cuerpo cuando Gmail lo devuelve y árbol de partes.
 */
public record MailMessage(
        String messageId,
        String threadId,
        String subject,
        String sender,
        List<String> recipients,
        Instant receivedAt,
        String snippet,
        boolean hasAttachments,
        String body,
        List<MailMessagePart> parts) {

    public MailMessage {
        recipients = recipients == null ? List.of() : List.copyOf(recipients);
        parts = parts == null ? List.of() : List.copyOf(parts);
    }
}
