package com.apphouse.mailbox.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Metadatos persistidos de un correo sincronizado. Nunca incluye el cuerpo. Java puro.
 */
public record MailMessageRecord(
        Long id,
        Long accountId,
        String gmailMessageId,
        String threadId,
        String sender,
        List<String> recipients,
        String subject,
        Instant receivedAt,
        Instant readAt,
        boolean hasAttachments,
        String snippet) {

    public static final int MAX_GMAIL_MESSAGE_ID_LENGTH = 255;

    public MailMessageRecord {
        if (accountId == null) {
            throw new IllegalArgumentException("Mail message accountId must not be null");
        }
        if (gmailMessageId == null || gmailMessageId.isBlank()) {
            throw new IllegalArgumentException("Mail message gmailMessageId must not be blank");
        }
        if (gmailMessageId.length() > MAX_GMAIL_MESSAGE_ID_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail message gmailMessageId must not exceed "
                            + MAX_GMAIL_MESSAGE_ID_LENGTH + " characters");
        }
        if (receivedAt == null) {
            throw new IllegalArgumentException("Mail message receivedAt must not be null");
        }
        if (readAt == null) {
            throw new IllegalArgumentException("Mail message readAt must not be null");
        }
        recipients = recipients == null ? List.of() : List.copyOf(recipients);
    }

    @Override
    public String toString() {
        return "MailMessageRecord[id=" + id
                + ", accountId=" + accountId
                + ", receivedAt=" + receivedAt
                + ", readAt=" + readAt
                + ", hasAttachments=" + hasAttachments + "]";
    }
}
