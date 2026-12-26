package com.apphouse.mailbox.domain.port.in;

import com.apphouse.mailbox.domain.model.MailAttachmentContent;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadOutcome;

/**
 * Caso de uso de descarga de adjuntos bajo demanda de un usuario y de forma desatendida.
 */
public interface MailAttachmentDownloadUseCase {

    MailAttachmentContent downloadForUser(String actorEmail, Long attachmentId);

    MailAttachmentDownloadOutcome downloadIfNeeded(Long attachmentId);
}
