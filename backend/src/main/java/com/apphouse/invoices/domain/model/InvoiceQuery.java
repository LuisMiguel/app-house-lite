package com.apphouse.invoices.domain.model;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Consulta paginada de facturas con filtros opcionales por proveedor, número de factura, documento
 * y rango inclusivo de fecha de emisión. Java puro.
 */
public record InvoiceQuery(
        int page,
        int size,
        String supplier,
        String invoiceNumber,
        String documentNumber,
        LocalDate from,
        LocalDate to) {

    public static final int MAX_PAGE_SIZE = 100;
    public static final int MAX_SUPPLIER_LENGTH = 32;
    public static final int MAX_INVOICE_NUMBER_LENGTH = 64;
    public static final int MAX_DOCUMENT_NUMBER_LENGTH = 64;

    public InvoiceQuery {
        if (page < 0) {
            throw new IllegalArgumentException(
                    "Invoice query page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Invoice query size must be between 1 and " + MAX_PAGE_SIZE);
        }
        supplier = normalize(supplier);
        if (supplier != null && supplier.length() > MAX_SUPPLIER_LENGTH) {
            throw new IllegalArgumentException(
                    "Invoice query supplier must not exceed " + MAX_SUPPLIER_LENGTH
                            + " characters");
        }
        invoiceNumber = normalize(invoiceNumber);
        if (invoiceNumber != null && invoiceNumber.length() > MAX_INVOICE_NUMBER_LENGTH) {
            throw new IllegalArgumentException(
                    "Invoice query invoiceNumber must not exceed " + MAX_INVOICE_NUMBER_LENGTH
                            + " characters");
        }
        documentNumber = normalize(documentNumber);
        if (documentNumber != null && documentNumber.length() > MAX_DOCUMENT_NUMBER_LENGTH) {
            throw new IllegalArgumentException(
                    "Invoice query documentNumber must not exceed " + MAX_DOCUMENT_NUMBER_LENGTH
                            + " characters");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "Invoice query from date must not be after to date");
        }
    }

    public static InvoiceQuery firstPage(
            String supplier, String invoiceNumber, String documentNumber,
            LocalDate from, LocalDate to) {
        return new InvoiceQuery(0, 20, supplier, invoiceNumber, documentNumber, from, to);
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }
}
