package com.apphouse.invoices.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.regex.Pattern;

/**
 * Cabecera de una factura. Java puro: sin dependencias de framework.
 *
 * <p>Los campos de origen ({@code ownerGroupId}, {@code source*} y {@code createdAt}) pueden ser
 * nulos mientras la factura procede del parser; al persistirla se completan con el contexto del
 * procesado. No expone datos personales en {@code toString}.</p>
 */
public record Invoice(
        Long id,
        Long ownerGroupId,
        InvoiceSupplier supplier,
        InvoiceType type,
        String invoiceNumber,
        String documentNumber,
        String issuerName,
        String issuerTaxId,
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
        BigDecimal paymentTotalAmount,
        String currency,
        Long sourceMessageId,
        Long sourceAttachmentId,
        Long sourceFilterId,
        Instant createdAt) {

    public static final int MAX_INVOICE_NUMBER_LENGTH = 64;
    public static final int MAX_DOCUMENT_NUMBER_LENGTH = 64;
    public static final int MAX_ISSUER_NAME_LENGTH = 255;
    public static final int MAX_ISSUER_TAX_ID_LENGTH = 32;
    public static final int MAX_HOLDER_NAME_LENGTH = 255;
    public static final int MAX_SUPPLY_ADDRESS_LENGTH = 500;
    public static final int MAX_CONTRACTED_PLAN_LENGTH = 255;
    public static final int MAX_CONTRACT_NUMBER_LENGTH = 64;
    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    public Invoice {
        if (supplier == null) {
            throw new IllegalArgumentException("Invoice supplier must not be null");
        }
        if (type == null) {
            throw new IllegalArgumentException("Invoice type must not be null");
        }
        if (invoiceNumber == null || invoiceNumber.isBlank()) {
            throw new IllegalArgumentException("Invoice number must not be blank");
        }
        invoiceNumber = invoiceNumber.trim();
        if (invoiceNumber.length() > MAX_INVOICE_NUMBER_LENGTH) {
            throw new IllegalArgumentException(
                    "Invoice number must not exceed " + MAX_INVOICE_NUMBER_LENGTH + " characters");
        }
        documentNumber = trimToNull(
                documentNumber, MAX_DOCUMENT_NUMBER_LENGTH, "documentNumber");
        issuerName = trimToNull(issuerName, MAX_ISSUER_NAME_LENGTH, "issuerName");
        issuerTaxId = trimToNull(issuerTaxId, MAX_ISSUER_TAX_ID_LENGTH, "issuerTaxId");
        holderName = trimToNull(holderName, MAX_HOLDER_NAME_LENGTH, "holderName");
        supplyAddress = trimToNull(supplyAddress, MAX_SUPPLY_ADDRESS_LENGTH, "supplyAddress");
        contractedPlan = trimToNull(contractedPlan, MAX_CONTRACTED_PLAN_LENGTH, "contractedPlan");
        contractNumber = trimToNull(contractNumber, MAX_CONTRACT_NUMBER_LENGTH, "contractNumber");
        if (billingPeriodStart != null && billingPeriodEnd != null
                && billingPeriodStart.isAfter(billingPeriodEnd)) {
            throw new IllegalArgumentException(
                    "Invoice billingPeriodStart must not be after billingPeriodEnd");
        }
        if (billedDays != null && billedDays < 0) {
            throw new IllegalArgumentException(
                    "Invoice billedDays must be greater than or equal to 0");
        }
        if (issueDate == null) {
            throw new IllegalArgumentException("Invoice issueDate must not be null");
        }
        if (totalAmount == null) {
            throw new IllegalArgumentException("Invoice totalAmount must not be null");
        }
        if (currency == null || !CURRENCY_PATTERN.matcher(currency).matches()) {
            throw new IllegalArgumentException("Invoice currency must match ^[A-Z]{3}$");
        }
    }

    public Invoice withId(Long newId) {
        return new Invoice(
                newId, ownerGroupId, supplier, type, invoiceNumber, documentNumber, issuerName,
                issuerTaxId, holderName, supplyAddress, contractedPlan, contractNumber,
                peakPowerKw, valleyPowerKw, billingPeriodStart, billingPeriodEnd, billedDays,
                issueDate, expectedPaymentDate, energyAmount, energyDiscountAmount,
                regulatedChargesAmount, servicesOtherAmount, vatAmount, totalAmount,
                paymentTotalAmount, currency, sourceMessageId, sourceAttachmentId, sourceFilterId,
                createdAt);
    }

    public Invoice withOrigin(
            Long newOwnerGroupId,
            Long newSourceMessageId,
            Long newSourceAttachmentId,
            Long newSourceFilterId,
            Instant newCreatedAt) {
        return new Invoice(
                id, newOwnerGroupId, supplier, type, invoiceNumber, documentNumber, issuerName,
                issuerTaxId, holderName, supplyAddress, contractedPlan, contractNumber,
                peakPowerKw, valleyPowerKw, billingPeriodStart, billingPeriodEnd, billedDays,
                issueDate, expectedPaymentDate, energyAmount, energyDiscountAmount,
                regulatedChargesAmount, servicesOtherAmount, vatAmount, totalAmount,
                paymentTotalAmount, currency, newSourceMessageId, newSourceAttachmentId,
                newSourceFilterId, newCreatedAt);
    }

    @Override
    public String toString() {
        return "Invoice[id=" + id
                + ", ownerGroupId=" + ownerGroupId
                + ", supplier=" + supplier
                + ", type=" + type
                + ", invoiceNumber=" + invoiceNumber
                + ", issueDate=" + issueDate
                + ", currency=" + currency + "]";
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
                    "Invoice " + field + " must not exceed " + maxLength + " characters");
        }
        return trimmed;
    }
}
