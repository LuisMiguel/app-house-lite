package com.apphouse.invoices.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Detalle de una factura con todos los campos de cabecera y sus líneas ordenadas. No incluye los
 * identificadores internos de origen ({@code source_*}).
 */
public record InvoiceDetailResponse(
        Long id,
        Long ownerGroupId,
        String supplierCode,
        String invoiceType,
        String invoiceNumber,
        String holderName,
        String supplyAddress,
        String contractedPlan,
        String contractNumber,
        BigDecimal peakPowerKw,
        BigDecimal valleyPowerKw,
        LocalDate billingPeriodStart,
        LocalDate billingPeriodEnd,
        Integer billedDays,
        LocalDate issueDate,
        LocalDate expectedPaymentDate,
        BigDecimal energyAmount,
        BigDecimal energyDiscountAmount,
        BigDecimal regulatedChargesAmount,
        BigDecimal servicesOtherAmount,
        BigDecimal vatAmount,
        BigDecimal totalAmount,
        String currency,
        Instant createdAt,
        List<InvoiceLineResponse> lines) {

    public InvoiceDetailResponse {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
