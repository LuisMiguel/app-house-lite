package com.apphouse.invoices.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Detalle específico de la factura del agua (relación uno a uno con la factura). Java puro. No
 * expone datos personales ni importes en {@code toString}.
 */
public record WaterInvoiceDetail(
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

    public static final int MAX_BILLING_PERIOD_LABEL_LENGTH = 128;
    public static final int MAX_METER_NUMBER_LENGTH = 64;
    public static final int MAX_CALIBER_LENGTH = 32;
    public static final int MAX_METER_TYPE_LENGTH = 64;
    public static final int MAX_READING_TYPE_LENGTH = 64;
    public static final int MAX_TARIFF_LENGTH = 128;
    public static final int MAX_CATEGORY_LENGTH = 128;
    public static final int MAX_MAIN_ACTIVITY_LENGTH = 255;

    public WaterInvoiceDetail {
        billingPeriodLabel = trimToNull(
                billingPeriodLabel, MAX_BILLING_PERIOD_LABEL_LENGTH, "billingPeriodLabel");
        meterNumber = trimToNull(meterNumber, MAX_METER_NUMBER_LENGTH, "meterNumber");
        caliber = trimToNull(caliber, MAX_CALIBER_LENGTH, "caliber");
        meterType = trimToNull(meterType, MAX_METER_TYPE_LENGTH, "meterType");
        readingType = trimToNull(readingType, MAX_READING_TYPE_LENGTH, "readingType");
        tariff = trimToNull(tariff, MAX_TARIFF_LENGTH, "tariff");
        category = trimToNull(category, MAX_CATEGORY_LENGTH, "category");
        mainActivity = trimToNull(mainActivity, MAX_MAIN_ACTIVITY_LENGTH, "mainActivity");
        if (billedDays != null && billedDays < 0) {
            throw new IllegalArgumentException(
                    "Water invoice detail billedDays must be greater than or equal to 0");
        }
        if (users != null && users < 0) {
            throw new IllegalArgumentException(
                    "Water invoice detail users must be greater than or equal to 0");
        }
    }

    @Override
    public String toString() {
        return "WaterInvoiceDetail[present=true]";
    }

    private static String trimToNull(String value, int maxLength, String field) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(
                    "Water invoice detail " + field + " must not exceed " + maxLength
                            + " characters");
        }
        return trimmed;
    }
}
