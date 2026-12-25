package com.apphouse.mailbox.domain.model;

import java.util.List;

/**
 * Página de cuentas de correo visibles para el actor con metadatos de paginación.
 */
public record MailAccountPage(
        List<MailAccount> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailAccountPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
