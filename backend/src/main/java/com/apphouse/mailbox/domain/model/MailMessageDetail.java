package com.apphouse.mailbox.domain.model;

import java.util.List;

/**
 * Detalle de un correo con la lista de adjuntos registrados (sin contenido).
 */
public record MailMessageDetail(
        MailMessageRecord message,
        List<MailAttachmentRecord> attachments) {

    public MailMessageDetail {
        if (message == null) {
            throw new IllegalArgumentException("Mail message detail message must not be null");
        }
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }
}
