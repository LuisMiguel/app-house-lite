package com.apphouse.mailfilters.api.dto;

import java.util.List;

/**
 * Página de ejecuciones (parejas filtro-correo) de un filtro de correo.
 */
public record MailFilterExecutionPageResponse(
        List<MailFilterExecutionResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailFilterExecutionPageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
