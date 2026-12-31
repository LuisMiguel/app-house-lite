package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Detalle de una factura con su cabecera, líneas ordenadas y detalle de agua opcional. Java puro.
 */
public record InvoiceDetail(
        Invoice invoice, List<InvoiceLine> lines, WaterInvoiceDetail waterDetail) {

    public InvoiceDetail {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice detail invoice must not be null");
        }
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    public InvoiceDetail(Invoice invoice, List<InvoiceLine> lines) {
        this(invoice, lines, null);
    }
}
