package com.apphouse.invoices.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Línea de detalle de una factura.
 */
public record InvoiceLineResponse(
        Long id,
        Long invoiceId,
        @Schema(description = "Tipo estable de línea")
        String lineType,
        String concept,
        @Schema(description = "Límite del bloque de consumo, si aplica")
        BigDecimal limitQuantity,
        BigDecimal quantity,
        String unit,
        BigDecimal unitPrice,
        BigDecimal discountPercent,
        @Schema(description = "Base imponible de la línea, si aplica")
        BigDecimal taxBaseAmount,
        @Schema(description = "Tipo de IVA en porcentaje; 0 indica exento", example = "21")
        BigDecimal vatRate,
        @Schema(description = "Importe de IVA de la línea, si aplica")
        BigDecimal vatAmount,
        BigDecimal amount,
        @Schema(description = "Importe total de la línea con IVA, si aplica")
        BigDecimal totalAmount,
        LocalDate periodEndDate,
        int sortOrder) {
}
