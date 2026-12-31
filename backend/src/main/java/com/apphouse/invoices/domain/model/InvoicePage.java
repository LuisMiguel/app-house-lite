package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Página de facturas con metadatos de paginación. Java puro.
 */
public record InvoicePage(
        List<Invoice> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public InvoicePage {
        content = content == null ? List.of() : List.copyOf(content);
    }
}
