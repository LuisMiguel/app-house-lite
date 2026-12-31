package com.apphouse.invoices.domain.model;

import java.util.List;

/**
 * Motivos estables de fallo del procesador Iberdrola. No incluyen contenido del correo ni del
 * PDF. Java puro.
 */
public final class IberdrolaInvoiceFailureReasons {

    public static final String NO_PDF_ATTACHMENT = "NO_PDF_ATTACHMENT";
    public static final String NOT_IBERDROLA_INVOICE = "NOT_IBERDROLA_INVOICE";
    public static final String PDF_TEXT_UNAVAILABLE = "PDF_TEXT_UNAVAILABLE";
    public static final String PDF_PASSWORD_REQUIRED = "PDF_PASSWORD_REQUIRED";
    public static final String PDF_PASSWORD_INVALID = "PDF_PASSWORD_INVALID";
    public static final String PROCESSOR_PASSWORD_UNAVAILABLE = "PROCESSOR_PASSWORD_UNAVAILABLE";
    public static final String INVOICE_TOTALS_MISMATCH = "INVOICE_TOTALS_MISMATCH";

    private static final List<String> ALL = List.of(
            NO_PDF_ATTACHMENT,
            NOT_IBERDROLA_INVOICE,
            PDF_TEXT_UNAVAILABLE,
            PDF_PASSWORD_REQUIRED,
            PDF_PASSWORD_INVALID,
            PROCESSOR_PASSWORD_UNAVAILABLE,
            INVOICE_TOTALS_MISMATCH);

    private IberdrolaInvoiceFailureReasons() {
    }

    public static List<String> all() {
        return ALL;
    }
}
