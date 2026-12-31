package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Factura extraída de un documento junto con sus líneas y su detalle de agua opcional. Java puro.
 */
public record InvoiceDraft(
        Invoice invoice, List<InvoiceLine> lines, WaterInvoiceDetail waterDetail) {

    public InvoiceDraft {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice draft invoice must not be null");
        }
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    public InvoiceDraft withInvoice(Invoice newInvoice) {
        return new InvoiceDraft(newInvoice, lines, waterDetail);
    }

    @Override
    public String toString() {
        return "InvoiceDraft[invoice=" + invoice + ", lines=" + lines.size()
                + ", waterDetail=" + (waterDetail != null) + "]";
    }
}
