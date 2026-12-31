package com.apphouse.invoices.domain.model;

/**
 * Resultado del parser Aqualia: documento con sus facturas extraídas o motivo de fallo estable.
 * Java puro. {@code toString} no expone datos personales, importes ni conceptos.
 */
public final class AqualiaInvoiceParseResult {

    private final InvoiceDocument document;
    private final String failureReason;

    private AqualiaInvoiceParseResult(InvoiceDocument document, String failureReason) {
        this.document = document;
        this.failureReason = failureReason;
    }

    public static AqualiaInvoiceParseResult success(InvoiceDocument document) {
        if (document == null) {
            throw new IllegalArgumentException("Parsed invoice document must not be null");
        }
        return new AqualiaInvoiceParseResult(document, null);
    }

    public static AqualiaInvoiceParseResult failure(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Parse failure reason must not be blank");
        }
        return new AqualiaInvoiceParseResult(null, reason);
    }

    public boolean isSuccess() {
        return failureReason == null;
    }

    public InvoiceDocument document() {
        if (!isSuccess()) {
            throw new IllegalStateException("Parse failed: " + failureReason);
        }
        return document;
    }

    public String failureReason() {
        return failureReason;
    }

    @Override
    public String toString() {
        return "AqualiaInvoiceParseResult[success=" + isSuccess()
                + ", failureReason=" + failureReason + "]";
    }
}
