package com.apphouse.mailbox.domain.model;

import java.util.List;

/**
 * Página de correos sincronizados de una cuenta con metadatos de paginación.
 */
public record MailMessagePage(
        List<MailMessageRecord> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailMessagePage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
