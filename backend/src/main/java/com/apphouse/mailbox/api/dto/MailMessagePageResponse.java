package com.apphouse.mailbox.api.dto;

import java.util.List;

/**
 * Página de correos sincronizados de una cuenta.
 */
public record MailMessagePageResponse(
        List<MailMessageResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailMessagePageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
