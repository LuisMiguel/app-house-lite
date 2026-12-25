package com.apphouse.mailbox.domain.model;

import java.util.List;

/**
 * Página de resumenes de mensajes devuelta por Gmail y token de la siguiente página (nulo si no
 * hay más).
 */
public record MailboxMessagePage(List<MailMessageSummary> messages, String nextPageToken) {

    public MailboxMessagePage {
        messages = messages == null ? List.of() : List.copyOf(messages);
    }
}
