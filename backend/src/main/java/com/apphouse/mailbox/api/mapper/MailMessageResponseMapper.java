package com.apphouse.mailbox.api.mapper;

import com.apphouse.mailbox.api.dto.MailMessageAttachmentResponse;
import com.apphouse.mailbox.api.dto.MailMessageDetailResponse;
import com.apphouse.mailbox.api.dto.MailMessagePageResponse;
import com.apphouse.mailbox.api.dto.MailMessageResponse;
import com.apphouse.mailbox.api.dto.MailSyncStateResponse;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailMessageDetail;
import com.apphouse.mailbox.domain.model.MailMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.model.MailSyncStateView;
import org.springframework.stereotype.Component;

/**
 * Traduce modelos de dominio de correos y sincronización a DTOs públicos, sin exponer
 * identificadores internos de Gmail ni rutas locales.
 */
@Component
public class MailMessageResponseMapper {

    public MailSyncStateResponse toStateResponse(MailSyncStateView view) {
        return new MailSyncStateResponse(
                view.accountId(),
                view.watermark(),
                view.lastSyncAt(),
                view.result(),
                view.newMessagesCount(),
                view.inProgress());
    }

    public MailMessageResponse toMessageResponse(MailMessageRecord message) {
        return new MailMessageResponse(
                message.id(),
                message.accountId(),
                message.threadId(),
                message.sender(),
                message.recipients(),
                message.subject(),
                message.receivedAt(),
                message.readAt(),
                message.hasAttachments(),
                message.snippet());
    }

    public MailMessagePageResponse toPageResponse(MailMessagePage page) {
        return new MailMessagePageResponse(
                page.content().stream().map(this::toMessageResponse).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages());
    }

    public MailMessageDetailResponse toDetailResponse(MailMessageDetail detail) {
        MailMessageRecord message = detail.message();
        return new MailMessageDetailResponse(
                message.id(),
                message.accountId(),
                message.threadId(),
                message.sender(),
                message.recipients(),
                message.subject(),
                message.receivedAt(),
                message.readAt(),
                message.hasAttachments(),
                message.snippet(),
                detail.attachments().stream().map(this::toAttachmentResponse).toList());
    }

    public MailMessageAttachmentResponse toAttachmentResponse(MailAttachmentRecord attachment) {
        return new MailMessageAttachmentResponse(
                attachment.id(),
                attachment.partId(),
                attachment.filename(),
                attachment.mimeType(),
                attachment.sizeBytes(),
                attachment.sha256(),
                attachment.status(),
                attachment.downloadedAt());
    }
}
