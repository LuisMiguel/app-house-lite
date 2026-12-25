package com.apphouse.mailbox.api.dto;

import com.apphouse.mailbox.domain.model.MailSyncResult;
import java.time.Instant;

/**
 * Estado de sincronización de una cuenta expuesto por la API.
 */
public record MailSyncStateResponse(
        Long accountId,
        Instant watermark,
        Instant lastSyncAt,
        MailSyncResult result,
        int newMessagesCount,
        boolean inProgress) {
}
