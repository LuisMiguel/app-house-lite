package com.apphouse.mailfilters.api.dto;

import java.util.List;

/**
 * Página de filtros de correo visibles con metadatos de paginación.
 */
public record MailFilterPageResponse(
        List<MailFilterResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterPageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
