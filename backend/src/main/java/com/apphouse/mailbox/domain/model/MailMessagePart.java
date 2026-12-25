package com.apphouse.mailbox.domain.model;

import java.util.List;

/**
 * Parte (MIME) de un mensaje de Gmail con sus hijos. Java puro, sin tipos de Gmail.
 */
public record MailMessagePart(
        String partId,
        String mimeType,
        String filename,
        long sizeBytes,
        String attachmentId,
        List<MailMessagePart> children) {

    public MailMessagePart {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
