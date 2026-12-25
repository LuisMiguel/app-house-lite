package com.apphouse.mailbox.domain.model;

import java.time.Instant;

/**
 * Filtros de listado de correos sincronizados de una cuenta.
 */
public record MailMessageFilter(
        String sender,
        String subject,
        Instant from,
        Instant to) {

    public MailMessageFilter {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
    }

    public static MailMessageFilter empty() {
        return new MailMessageFilter(null, null, null, null);
    }
}
