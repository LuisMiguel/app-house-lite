package com.apphouse.mailbox.infrastructure.persistence;

import com.apphouse.mailbox.domain.model.MailAttachmentRecord;

/**
 * Mapeo explícito entre {@link MailAttachmentRecord} y {@link MailAttachmentJpaEntity}.
 */
public class MailAttachmentMapper {

    public MailAttachmentRecord toDomain(MailAttachmentJpaEntity entity) {
        return new MailAttachmentRecord(
                entity.getId(),
                entity.getMessageId(),
                entity.getPartId(),
                entity.getGmailAttachmentId(),
                entity.getFilename(),
                entity.getMimeType(),
                entity.getSizeBytes(),
                entity.getSha256(),
                entity.getLocalPath(),
                entity.getStatus(),
                entity.getDownloadedAt(),
                entity.getErrorReason());
    }

    public MailAttachmentJpaEntity toEntity(MailAttachmentRecord attachment, Long messageId) {
        return new MailAttachmentJpaEntity(
                attachment.id(),
                messageId,
                attachment.partId(),
                attachment.gmailAttachmentId(),
                attachment.filename(),
                attachment.mimeType(),
                attachment.sizeBytes(),
                attachment.sha256(),
                attachment.localPath(),
                attachment.status(),
                attachment.downloadedAt(),
                attachment.errorReason());
    }
}
