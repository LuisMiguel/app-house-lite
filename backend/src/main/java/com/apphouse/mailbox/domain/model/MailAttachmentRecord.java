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
        Instant downloadedAt,
        String errorReason) {

    public static final int MAX_PART_ID_LENGTH = 255;
    public static final int MAX_ERROR_REASON_LENGTH = 500;
    public static final int MAX_SHA256_LENGTH = 64;
    public static final int MAX_LOCAL_PATH_LENGTH = 1000;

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
        if (errorReason != null) {
            if (errorReason.isBlank()) {
                throw new IllegalArgumentException(
                        "Mail attachment errorReason must not be blank");
            }
            if (errorReason.length() > MAX_ERROR_REASON_LENGTH) {
                throw new IllegalArgumentException(
                        "Mail attachment errorReason must not exceed "
                                + MAX_ERROR_REASON_LENGTH + " characters");
            }
        }
        if (sha256 != null && sha256.length() > MAX_SHA256_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail attachment sha256 must not exceed "
                            + MAX_SHA256_LENGTH + " characters");
        }
        if (localPath != null && localPath.length() > MAX_LOCAL_PATH_LENGTH) {
            throw new IllegalArgumentException(
                    "Mail attachment localPath must not exceed "
                            + MAX_LOCAL_PATH_LENGTH + " characters");
        }
    }

    /**
     * Transiciona el adjunto a {@code DOWNLOADED} con los metadatos de la descarga correcta y sin
     * motivo de error.
     */
    public MailAttachmentRecord withDownloaded(
            String newLocalPath, String newSha256, long newSizeBytes, Instant newDownloadedAt) {
        if (newLocalPath == null || newLocalPath.isBlank()) {
            throw new IllegalArgumentException(
                    "Mail attachment localPath must not be blank when downloaded");
        }
        if (newSha256 == null || newSha256.isBlank()) {
            throw new IllegalArgumentException(
                    "Mail attachment sha256 must not be blank when downloaded");
        }
        if (newDownloadedAt == null) {
            throw new IllegalArgumentException(
                    "Mail attachment downloadedAt must not be null when downloaded");
        }
        return new MailAttachmentRecord(
                id, messageId, partId, gmailAttachmentId, filename, mimeType,
                newSizeBytes, newSha256, newLocalPath, MailAttachmentStatus.DOWNLOADED,
                newDownloadedAt, null);
    }

    /**
     * Transiciona el adjunto a {@code ERROR} con un motivo breve y sin ruta local.
     */
    public MailAttachmentRecord withError(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "Mail attachment errorReason must not be blank when status is ERROR");
        }
        return new MailAttachmentRecord(
                id, messageId, partId, gmailAttachmentId, filename, mimeType,
                sizeBytes, sha256, null, MailAttachmentStatus.ERROR, downloadedAt, reason);
    }

    /**
     * Transiciona el adjunto a {@code PURGED} conservando los metadatos y anulando la ruta local.
     */
    public MailAttachmentRecord withPurged() {
        return new MailAttachmentRecord(
                id, messageId, partId, gmailAttachmentId, filename, mimeType,
                sizeBytes, sha256, null, MailAttachmentStatus.PURGED, downloadedAt, null);
    }

    @Override
    public String toString() {
        return "MailAttachmentRecord[id=" + id
                + ", messageId=" + messageId
                + ", status=" + status
                + ", sizeBytes=" + sizeBytes + "]";
    }
}
