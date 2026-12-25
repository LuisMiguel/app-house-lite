package com.apphouse.mailbox.api.dto;

import java.util.List;

/**
 * Página de cuentas de correo visibles con metadatos de paginación.
 */
public record MailAccountPageResponse(
        List<MailAccountResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailAccountPageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
