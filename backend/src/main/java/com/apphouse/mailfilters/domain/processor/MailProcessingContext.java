package com.apphouse.mailfilters.domain.processor;

import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailfilters.domain.model.MailFilter;
import java.util.List;

/**
 * Contexto de procesado de un correo: metadatos del mensaje, adjuntos ya descargados, grupo
 * propietario, filtro que originó el procesado y contraseña de apertura de PDFs redactada. Java
 * puro.
 */
public record MailProcessingContext(
        MailMessageRecord message,
        List<MailAttachment> attachments,
        Long ownerGroupId,
        MailFilter filter,
        ProcessorPassword processorPassword) {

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
        processorPassword = processorPassword == null
                ? ProcessorPassword.absent()
                : processorPassword;
    }

    /**
     * Constructor compatible sin contraseña de procesado disponible.
     */
    public MailProcessingContext(
            MailMessageRecord message,
            List<MailAttachment> attachments,
            Long ownerGroupId,
            MailFilter filter) {
        this(message, attachments, ownerGroupId, filter, ProcessorPassword.absent());
    }
}
