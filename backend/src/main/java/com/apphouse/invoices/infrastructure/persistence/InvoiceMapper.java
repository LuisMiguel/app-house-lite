package com.apphouse.invoices.infrastructure.persistence;

import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.WaterInvoiceDetail;

/**
 * Mapeo explícito entre los modelos de dominio de facturas y sus entidades JPA.
 */
public class InvoiceMapper {

    public Invoice toDomain(InvoiceJpaEntity entity) {
        return new Invoice(
                entity.getId(),
                entity.getOwnerGroupId(),
                InvoiceSupplier.valueOf(entity.getSupplierCode()),
                InvoiceType.valueOf(entity.getInvoiceType()),
                entity.getInvoiceNumber(),
                entity.getDocumentNumber(),
                entity.getIssuerName(),
                entity.getIssuerTaxId(),
                entity.getHolderName(),
                entity.getSupplyAddress(),
                entity.getContractedPlan(),
                entity.getContractNumber(),
                entity.getPeakPowerKw(),
                entity.getValleyPowerKw(),
                entity.getBillingPeriodStart(),
                entity.getBillingPeriodEnd(),
                entity.getBilledDays(),
                entity.getIssueDate(),
                entity.getExpectedPaymentDate(),
                entity.getEnergyAmount(),
                entity.getEnergyDiscountAmount(),
                entity.getRegulatedChargesAmount(),
                entity.getServicesOtherAmount(),
                entity.getVatAmount(),
                entity.getTotalAmount(),
                entity.getPaymentTotalAmount(),
                entity.getCurrency(),
                entity.getSourceMessageId(),
                entity.getSourceAttachmentId(),
                entity.getSourceFilterId(),
                entity.getCreatedAt());
    }

    public InvoiceJpaEntity toEntity(Invoice invoice) {
        return new InvoiceJpaEntity(
                invoice.id(),
                invoice.ownerGroupId(),
                invoice.supplier().code(),
                invoice.type().code(),
                invoice.invoiceNumber(),
                invoice.documentNumber(),
                invoice.issuerName(),
                invoice.issuerTaxId(),
                invoice.holderName(),
                invoice.supplyAddress(),
                invoice.contractedPlan(),
                invoice.contractNumber(),
                invoice.peakPowerKw(),
                invoice.valleyPowerKw(),
                invoice.billingPeriodStart(),
                invoice.billingPeriodEnd(),
                invoice.billedDays(),
                invoice.issueDate(),
                invoice.expectedPaymentDate(),
                invoice.energyAmount(),
                invoice.energyDiscountAmount(),
                invoice.regulatedChargesAmount(),
                invoice.servicesOtherAmount(),
                invoice.vatAmount(),
                invoice.totalAmount(),
                invoice.paymentTotalAmount(),
                invoice.currency(),
                invoice.sourceMessageId(),
                invoice.sourceAttachmentId(),
                invoice.sourceFilterId(),
                invoice.createdAt());
    }

    public InvoiceLine toDomain(InvoiceLineJpaEntity entity) {
        return new InvoiceLine(
                entity.getId(),
                entity.getInvoiceId(),
                InvoiceLineType.valueOf(entity.getLineType()),
                entity.getConcept(),
                entity.getLimitQuantity(),
                entity.getQuantity(),
                entity.getUnit(),
                entity.getUnitPrice(),
                entity.getDiscountPercent(),
                entity.getTaxBaseAmount(),
                entity.getVatRate(),
                entity.getVatAmount(),
                entity.getAmount(),
                entity.getTotalAmount(),
                entity.getPeriodEndDate(),
                entity.getSortOrder());
    }

    public InvoiceLineJpaEntity toEntity(InvoiceLine line) {
        return new InvoiceLineJpaEntity(
                line.id(),
                line.invoiceId(),
                line.lineType().code(),
                line.concept(),
                line.limitQuantity(),
                line.quantity(),
                line.unit(),
                line.unitPrice(),
                line.discountPercent(),
                line.taxBaseAmount(),
                line.vatRate(),
                line.vatAmount(),
                line.amount(),
                line.totalAmount(),
                line.periodEndDate(),
                line.sortOrder());
    }

    public WaterInvoiceDetail toDomain(WaterInvoiceDetailJpaEntity entity) {
        return new WaterInvoiceDetail(
                entity.getBillingPeriodLabel(),
                entity.getMeterNumber(),
                entity.getCaliber(),
                entity.getMaxFlowM3h(),
                entity.getMeterType(),
                entity.getPreviousReading(),
                entity.getPreviousReadingDate(),
                entity.getCurrentReading(),
                entity.getCurrentReadingDate(),
                entity.getConsumptionM3(),
                entity.getReadingType(),
                entity.getBilledDays(),
                entity.getTariff(),
                entity.getCategory(),
                entity.getMainActivity(),
                entity.getUsers(),
                entity.getAverageDailyConsumptionM3(),
                entity.getAverageDailyAmount());
    }

    public WaterInvoiceDetailJpaEntity toEntity(WaterInvoiceDetail detail, Long invoiceId) {
        return new WaterInvoiceDetailJpaEntity(
                invoiceId,
                detail.billingPeriodLabel(),
                detail.meterNumber(),
                detail.caliber(),
                detail.maxFlowM3h(),
                detail.meterType(),
                detail.previousReading(),
                detail.previousReadingDate(),
                detail.currentReading(),
                detail.currentReadingDate(),
                detail.consumptionM3(),
                detail.readingType(),
                detail.billedDays(),
                detail.tariff(),
                detail.category(),
                detail.mainActivity(),
                detail.users(),
                detail.averageDailyConsumptionM3(),
                detail.averageDailyAmount());
    }
}
