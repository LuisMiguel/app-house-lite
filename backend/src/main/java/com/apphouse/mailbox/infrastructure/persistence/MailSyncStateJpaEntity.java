package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailSyncResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Entidad JPA de {@code mail_sync_state} (una fila por cuenta). Solo existe en infraestructura.
 */
@Entity
@Table(name = "mail_sync_state")
public class MailSyncStateJpaEntity {

    @Id
    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "watermark")
    private Instant watermark;

    @Column(name = "last_sync_at", nullable = false)
    private Instant lastSyncAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 32)
    private MailSyncResult result;

    @Column(name = "new_messages_count", nullable = false)
    private int newMessagesCount;

    @Column(name = "attachments_reconciled_at")
    private Instant attachmentsReconciledAt;

    protected MailSyncStateJpaEntity() {
        // Requerido por JPA
    }

    public MailSyncStateJpaEntity(
            Long accountId,
            Instant watermark,
            Instant lastSyncAt,
            MailSyncResult result,
            int newMessagesCount,
            Instant attachmentsReconciledAt) {
        this.accountId = accountId;
        this.watermark = watermark;
        this.lastSyncAt = lastSyncAt;
        this.result = result;
        this.newMessagesCount = newMessagesCount;
        this.attachmentsReconciledAt = attachmentsReconciledAt;
    }

    public Long getAccountId() {
        return accountId;
    }

    public Instant getWatermark() {
        return watermark;
    }

    public Instant getLastSyncAt() {
        return lastSyncAt;
    }

    public MailSyncResult getResult() {
        return result;
    }

    public int getNewMessagesCount() {
        return newMessagesCount;
    }

    public Instant getAttachmentsReconciledAt() {
        return attachmentsReconciledAt;
    }
}
