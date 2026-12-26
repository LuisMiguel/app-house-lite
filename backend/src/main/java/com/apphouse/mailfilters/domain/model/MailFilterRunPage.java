package com.apphouse.mailfilters.domain.model;

import java.util.List;

/**
 * Página del histórico de ejecuciones (runs) de un filtro. Java puro.
 */
public record MailFilterRunPage(
        List<MailFilterRun> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterRunPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
