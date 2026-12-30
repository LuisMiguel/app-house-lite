package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Detalle de una factura con su cabecera y líneas ordenadas. Java puro.
 */
public record InvoiceDetail(Invoice invoice, List<InvoiceLine> lines) {

    public InvoiceDetail {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice detail invoice must not be null");
        }
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
