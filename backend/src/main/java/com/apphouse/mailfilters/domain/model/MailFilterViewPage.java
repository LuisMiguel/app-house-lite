package com.apphouse.mailfilters.domain.model;

import java.util.List;

/**
 * Página de filtros visibles con el grupo propietario de la cuenta de cada filtro.
 */
public record MailFilterViewPage(
        List<MailFilterView> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterViewPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
