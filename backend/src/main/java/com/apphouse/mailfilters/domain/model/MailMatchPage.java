package com.apphouse.mailfilters.domain.model;

import com.apphouse.mailbox.domain.model.MailMessageRecord;
import java.util.List;

/**
 * Página de correos que coinciden con un filtro, con metadatos de paginación exactos.
 */
public record MailMatchPage(
        List<MailMessageRecord> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public MailMatchPage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
