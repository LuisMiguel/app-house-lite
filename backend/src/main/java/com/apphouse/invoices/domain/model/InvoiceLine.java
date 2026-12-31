package com.apphouse.invoices.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Línea de detalle de una factura. Java puro. No expone importes ni conceptos en {@code toString}.
 */
public record InvoiceLine(
        Long id,
        Long invoiceId,
        InvoiceLineType lineType,
        String concept,
        BigDecimal limitQuantity,
        BigDecimal quantity,
        String unit,
        BigDecimal unitPrice,
        BigDecimal discountPercent,
        BigDecimal taxBaseAmount,
        BigDecimal vatRate,
        BigDecimal vatAmount,
        BigDecimal amount,
        BigDecimal totalAmount,
        LocalDate periodEndDate,
        int sortOrder) {

    public static final int MAX_CONCEPT_LENGTH = 255;
    public static final int MAX_UNIT_LENGTH = 32;

    public InvoiceLine {
        if (lineType == null) {
            throw new IllegalArgumentException("Invoice line type must not be null");
        }
        if (concept == null || concept.isBlank()) {
            throw new IllegalArgumentException("Invoice line concept must not be blank");
        }
        concept = concept.trim();
        if (concept.length() > MAX_CONCEPT_LENGTH) {
            throw new IllegalArgumentException(
                    "Invoice line concept must not exceed " + MAX_CONCEPT_LENGTH + " characters");
        }
        if (unit != null) {
            unit = unit.trim();
            if (unit.isEmpty()) {
                unit = null;
            } else if (unit.length() > MAX_UNIT_LENGTH) {
                throw new IllegalArgumentException(
                        "Invoice line unit must not exceed " + MAX_UNIT_LENGTH + " characters");
            }
        }
        if (discountPercent != null
                && (discountPercent.compareTo(BigDecimal.ZERO) < 0
                        || discountPercent.compareTo(new BigDecimal("100")) > 0)) {
            throw new IllegalArgumentException(
                    "Invoice line discountPercent must be between 0 and 100");
        }
        if (vatRate != null
                && (vatRate.compareTo(BigDecimal.ZERO) < 0
                        || vatRate.compareTo(new BigDecimal("100")) > 0)) {
            throw new IllegalArgumentException("Invoice line vatRate must be between 0 and 100");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Invoice line amount must not be null");
        }
        if (sortOrder < 0) {
            throw new IllegalArgumentException(
                    "Invoice line sortOrder must be greater than or equal to 0");
        }
    }

    public InvoiceLine withInvoiceId(Long newInvoiceId) {
        return new InvoiceLine(
                id, newInvoiceId, lineType, concept, limitQuantity, quantity, unit, unitPrice,
                discountPercent, taxBaseAmount, vatRate, vatAmount, amount, totalAmount,
                periodEndDate, sortOrder);
    }

    public InvoiceLine withId(Long newId) {
        return new InvoiceLine(
                newId, invoiceId, lineType, concept, limitQuantity, quantity, unit, unitPrice,
                discountPercent, taxBaseAmount, vatRate, vatAmount, amount, totalAmount,
                periodEndDate, sortOrder);
    }

    @Override
    public String toString() {
        return "InvoiceLine[id=" + id
                + ", invoiceId=" + invoiceId
                + ", lineType=" + lineType
                + ", sortOrder=" + sortOrder + "]";
    }
}
