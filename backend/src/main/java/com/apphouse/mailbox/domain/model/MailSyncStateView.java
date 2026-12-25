package com.apphouse.mailbox.domain.model;

import java.time.Instant;

/**
 * Vista de estado de sincronización de una cuenta, con indicador de bloqueo en curso.
 */
public record MailSyncStateView(
        Long accountId,
        Instant watermark,
        Instant lastSyncAt,
        MailSyncResult result,
        int newMessagesCount,
        boolean inProgress) {

    public MailSyncStateView {
        if (accountId == null) {
            throw new IllegalArgumentException("Mail sync state view accountId must not be null");
        }
        if (result == null && lastSyncAt != null) {
            throw new IllegalArgumentException(
                    "Mail sync state view result must not be null when lastSyncAt is set");
        }
        if (newMessagesCount < 0) {
            throw new IllegalArgumentException(
                    "Mail sync state view newMessagesCount must be greater than or equal to 0");
        }
    }

    public static MailSyncStateView neverSynced(Long accountId, boolean inProgress) {
        return new MailSyncStateView(accountId, null, null, null, 0, inProgress);
    }
}
