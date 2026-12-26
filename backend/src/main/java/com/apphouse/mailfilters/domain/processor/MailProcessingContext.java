package com.apphouse.mailfilters.domain.processor;

import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailfilters.domain.model.MailFilter;
import java.util.List;

/**
 * Contexto de procesado de un correo: metadatos del mensaje, adjuntos ya descargados, grupo
 * propietario y filtro que originó el procesado. Java puro.
 */
public record MailProcessingContext(
        MailMessageRecord message,
        List<MailAttachment> attachments,
        Long ownerGroupId,
        MailFilter filter) {

    public MailProcessingContext {
        if (message == null) {
            throw new IllegalArgumentException("Mail processing message must not be null");
        }
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
        if (ownerGroupId == null) {
            throw new IllegalArgumentException("Mail processing ownerGroupId must not be null");
        }
        if (filter == null) {
            throw new IllegalArgumentException("Mail processing filter must not be null");
        }
    }
}
