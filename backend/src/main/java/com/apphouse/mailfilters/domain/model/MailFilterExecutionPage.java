package com.apphouse.mailfilters.domain.model;

import java.util.List;

/**
 * Página de ejecuciones de un filtro. Java puro.
 */
public record MailFilterExecutionPage(
        List<MailFilterExecutionView> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterExecutionPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
