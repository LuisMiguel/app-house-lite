package com.apphouse.invoices.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Resumen de una factura en el listado paginado.
 */
public record InvoiceSummaryResponse(
        @Schema(description = "Identificador interno de la factura")
        Long id,
        @Schema(description = "Código del proveedor", example = "IBERDROLA")
        String supplierCode,
        @Schema(description = "Tipo de factura", example = "ELECTRICITY")
        String invoiceType,
        String invoiceNumber,
        @Schema(description = "Número de documento común a varias facturas del mismo PDF")
        String documentNumber,
        LocalDate issueDate,
        LocalDate billingPeriodStart,
        LocalDate billingPeriodEnd,
        BigDecimal totalAmount,
        @Schema(description = "Total a pagar del documento, si la factura lo expone")
        BigDecimal paymentTotalAmount,
        String currency) {
}
