package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Documento que agrupa una o varias facturas extraídas de un mismo PDF (Aqualia genera dos: agua y
 * basura). Java puro.
 */
public record InvoiceDocument(List<InvoiceDraft> invoices) {

    public InvoiceDocument {
        if (invoices == null || invoices.isEmpty()) {
            throw new IllegalArgumentException("Invoice document must contain at least one invoice");
        }
        invoices = List.copyOf(invoices);
    }

    public InvoiceDocument withInvoices(List<InvoiceDraft> newInvoices) {
        return new InvoiceDocument(newInvoices);
    }

    @Override
    public String toString() {
        return "InvoiceDocument[invoices=" + invoices.size() + "]";
    }
}
