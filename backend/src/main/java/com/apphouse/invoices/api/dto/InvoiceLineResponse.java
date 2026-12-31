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
        BigDecimal quantity,
        String unit,
        BigDecimal unitPrice,
        BigDecimal discountPercent,
        BigDecimal amount,
        LocalDate periodEndDate,
        int sortOrder) {
}
