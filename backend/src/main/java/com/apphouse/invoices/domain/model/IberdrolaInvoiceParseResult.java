package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Resultado del parser Iberdrola: factura y líneas extraídas o motivo de fallo estable. Java puro.
 * {@code toString} no expone datos personales, importes ni conceptos.
 */
public final class IberdrolaInvoiceParseResult {

    private final Invoice invoice;
    private final List<InvoiceLine> lines;
    private final String failureReason;

    private IberdrolaInvoiceParseResult(
            Invoice invoice, List<InvoiceLine> lines, String failureReason) {
        this.invoice = invoice;
        this.lines = lines == null ? List.of() : List.copyOf(lines);
        this.failureReason = failureReason;
    }

    public static IberdrolaInvoiceParseResult success(Invoice invoice, List<InvoiceLine> lines) {
        if (invoice == null) {
            throw new IllegalArgumentException("Parsed invoice must not be null");
        }
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Parsed invoice lines must not be empty");
        }
        return new IberdrolaInvoiceParseResult(invoice, lines, null);
    }

    public static IberdrolaInvoiceParseResult failure(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Parse failure reason must not be blank");
        }
        return new IberdrolaInvoiceParseResult(null, List.of(), reason);
    }

    public boolean isSuccess() {
        return failureReason == null;
    }

    public Invoice invoice() {
        if (!isSuccess()) {
            throw new IllegalStateException("Parse failed: " + failureReason);
        }
        return invoice;
    }

    public List<InvoiceLine> lines() {
        if (!isSuccess()) {
            throw new IllegalStateException("Parse failed: " + failureReason);
        }
        return lines;
    }

    public String failureReason() {
        return failureReason;
    }

    @Override
    public String toString() {
        return "IberdrolaInvoiceParseResult[success=" + isSuccess()
                + ", failureReason=" + failureReason + "]";
    }
}
