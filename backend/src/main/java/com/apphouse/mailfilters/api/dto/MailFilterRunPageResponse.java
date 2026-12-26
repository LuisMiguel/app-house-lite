package com.apphouse.mailfilters.api.dto;

import java.util.List;

/**
 * Página del histórico de ejecuciones (runs) de un filtro de correo.
 */
public record MailFilterRunPageResponse(
        List<MailFilterRunResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterRunPageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
