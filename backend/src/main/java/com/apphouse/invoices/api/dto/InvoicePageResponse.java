package com.apphouse.invoices.api.dto;

import java.util.List;

/**
 * Página de facturas visibles con metadatos de paginación.
 */
public record InvoicePageResponse(
        List<InvoiceSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public InvoicePageResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
