package com.apphouse.mailfilters.api.dto;

import java.util.List;

/**
 * Página exacta de correos que coinciden con un filtro.
 */
public record MailFilterMatchPageResponse(
        List<MailFilterMatchMessageResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterMatchPageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
