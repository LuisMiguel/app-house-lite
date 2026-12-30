package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailAccount;

/**
 * Mapeo explícito entre {@link MailAccount} de dominio y {@link MailAccountJpaEntity}.
 */
public class MailAccountMapper {

    public MailAccount toDomain(MailAccountJpaEntity entity) {
        return new MailAccount(
                entity.getId(),
                entity.getName(),
                entity.getEmail(),
                entity.getDescription(),
                entity.getGroupId(),
                entity.getStatus(),
                entity.getRefreshTokenEncrypted(),
                entity.getConnectedAt(),
                entity.getLastErrorAt(),
                entity.getLastErrorMessage(),
                entity.getCreatedAt(),
                entity.getVersion());
    }

    public MailAccountJpaEntity toEntity(MailAccount account) {
        return new MailAccountJpaEntity(
                account.id(),
                account.name(),
                account.email(),
                account.description(),
                account.groupId(),
                account.status(),
                account.refreshTokenEncrypted(),
                account.connectedAt(),
                account.lastErrorAt(),
                account.lastErrorMessage(),
                account.createdAt(),
                account.version());
    }
}
