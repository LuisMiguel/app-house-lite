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
        int newMessagesCount) {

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

    @Override
    public String toString() {
        return "MailSyncState[accountId=" + accountId
                + ", lastSyncAt=" + lastSyncAt
                + ", result=" + result
                + ", newMessagesCount=" + newMessagesCount + "]";
    }
}
