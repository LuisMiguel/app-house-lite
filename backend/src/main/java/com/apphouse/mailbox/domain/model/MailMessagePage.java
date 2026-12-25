package com.apphouse.mailbox.domain.model;

import java.util.List;

/**
 * Página de mensajes de Gmail y token de la siguiente página (nulo si no hay más).
 */
public record MailMessagePage(List<MailMessageSummary> messages, String nextPageToken) {

    public MailMessagePage {
        messages = messages == null ? List.of() : List.copyOf(messages);
    }
}
