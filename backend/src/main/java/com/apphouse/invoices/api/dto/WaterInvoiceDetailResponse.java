package com.apphouse.invoices.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Detalle específico de la factura del agua (contador, lecturas, consumo y tarifa).
 */
public record WaterInvoiceDetailResponse(
        String billingPeriodLabel,
        String meterNumber,
        String caliber,
        BigDecimal maxFlowM3h,
        String meterType,
        BigDecimal previousReading,
        LocalDate previousReadingDate,
        BigDecimal currentReading,
        LocalDate currentReadingDate,
        BigDecimal consumptionM3,
        String readingType,
        Integer billedDays,
        String tariff,
        String category,
        String mainActivity,
        Integer users,
        BigDecimal averageDailyConsumptionM3,
        BigDecimal averageDailyAmount) {
}
