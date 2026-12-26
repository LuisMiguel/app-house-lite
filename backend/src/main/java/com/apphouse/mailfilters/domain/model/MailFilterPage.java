package com.apphouse.mailfilters.domain.model;

import java.util.List;

/**
 * Página de filtros de correo con metadatos de paginación.
 */
public record MailFilterPage(
        List<MailFilter> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
