package com.apphouse.mailbox.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Detalle de un correo con sus adjuntos registrados.
 */
public record MailMessageDetailResponse(
        Long id,
        Long accountId,
        String threadId,
        String sender,
        List<String> recipients,
        String subject,
        Instant receivedAt,
        Instant readAt,
        boolean hasAttachments,
        String snippet,
        List<MailMessageAttachmentResponse> attachments) {

    public MailMessageDetailResponse {
        recipients = recipients == null ? List.of() : List.copyOf(recipients);
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }
}
