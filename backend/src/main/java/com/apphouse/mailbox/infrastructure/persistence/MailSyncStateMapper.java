package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailSyncState;

/**
 * Mapeo explícito entre {@link MailSyncState} y {@link MailSyncStateJpaEntity}.
 */
public class MailSyncStateMapper {

    public MailSyncState toDomain(MailSyncStateJpaEntity entity) {
        return new MailSyncState(
                entity.getAccountId(),
                entity.getWatermark(),
                entity.getLastSyncAt(),
                entity.getResult(),
                entity.getNewMessagesCount(),
                entity.getAttachmentsReconciledAt());
    }

    public MailSyncStateJpaEntity toEntity(MailSyncState state) {
        return new MailSyncStateJpaEntity(
                state.accountId(),
                state.watermark(),
                state.lastSyncAt(),
                state.result(),
                state.newMessagesCount(),
                state.attachmentsReconciledAt());
    }
}
