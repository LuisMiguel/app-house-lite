package com.apphouse.mailbox.domain.model;

import java.time.Instant;

/**
 * Metadatos persistidos de un adjunto de correo. No incluye contenido binario. Java puro.
 */
public record MailAttachmentRecord(
        Long id,
        Long messageId,
        String partId,
        String gmailAttachmentId,
        String filename,
        String mimeType,
        long sizeBytes,
        String sha256,
        String localPath,
        MailAttachmentStatus status,
        Instant downloadedAt) {

    public static final int MAX_PART_ID_LENGTH = 255;

    public MailAttachmentRecord {
        if (partId == null || partId.isBlank()) {
            throw new IllegalArgumentException("Mail attachment partId must not be blank");
        }
        if (partId.length() > MAX_PART_ID_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail attachment partId must not exceed "
                            + MAX_PART_ID_LENGTH + " characters");
        }
        if (sizeBytes < 0) {
            throw new IllegalArgumentException(
                    "Mail attachment sizeBytes must be greater than or equal to 0");
        }
        if (status == null) {
            throw new IllegalArgumentException("Mail attachment status must not be null");
        }
    }

    @Override
    public String toString() {
        return "MailAttachmentRecord[id=" + id
                + ", messageId=" + messageId
                + ", status=" + status
                + ", sizeBytes=" + sizeBytes + "]";
    }
}
