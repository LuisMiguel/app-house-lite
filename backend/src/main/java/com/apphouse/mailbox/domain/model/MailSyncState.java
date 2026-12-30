package com.apphouse.mailbox.domain.model;

import java.time.Instant;

/**
 * Estado persistido de la última sincronización de una cuenta de correo. Java puro.
 */
public record MailSyncState(
        Long accountId,
        Instant watermark,
        Instant lastSyncAt,
        MailSyncResult result,
        int newMessagesCount,
        Instant attachmentsReconciledAt) {

    public MailSyncState {
        if (accountId == null) {
            throw new IllegalArgumentException("Mail sync state accountId must not be null");
        }
        if (lastSyncAt == null) {
            throw new IllegalArgumentException("Mail sync state lastSyncAt must not be null");
        }
        if (result == null) {
            throw new IllegalArgumentException("Mail sync state result must not be null");
        }
        if (newMessagesCount < 0) {
            throw new IllegalArgumentException(
                    "Mail sync state newMessagesCount must be greater than or equal to 0");
        }
    }

    public MailSyncState(
            Long accountId,
            Instant watermark,
            Instant lastSyncAt,
            MailSyncResult result,
            int newMessagesCount) {
        this(accountId, watermark, lastSyncAt, result, newMessagesCount, null);
    }

    /**
     * Registra el resultado de una sincronización conservando la marca de reconciliación previa.
     */
    public MailSyncState withOutcome(
            Instant newWatermark,
            Instant newLastSyncAt,
            MailSyncResult newResult,
            int newMessages) {
        return new MailSyncState(
                accountId, newWatermark, newLastSyncAt, newResult, newMessages,
                attachmentsReconciledAt);
    }

    /**
     * Marca la reconciliación de adjuntos como completada en la fecha indicada.
     */
    public MailSyncState withAttachmentsReconciledAt(Instant reconciledAt) {
        return new MailSyncState(
                accountId, watermark, lastSyncAt, result, newMessagesCount, reconciledAt);
    }

    @Override
    public String toString() {
        return "MailSyncState[accountId=" + accountId
                + ", lastSyncAt=" + lastSyncAt
                + ", result=" + result
                + ", newMessagesCount=" + newMessagesCount + "]";
    }
}
