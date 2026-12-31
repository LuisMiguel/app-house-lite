package com.apphouse.invoices.infrastructure.persistence;

import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;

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
                entity.getQuantity(),
                entity.getUnit(),
                entity.getUnitPrice(),
                entity.getDiscountPercent(),
                entity.getAmount(),
                entity.getPeriodEndDate(),
                entity.getSortOrder());
    }

    public InvoiceLineJpaEntity toEntity(InvoiceLine line) {
        return new InvoiceLineJpaEntity(
                line.id(),
                line.invoiceId(),
                line.lineType().code(),
                line.concept(),
                line.quantity(),
                line.unit(),
                line.unitPrice(),
                line.discountPercent(),
                line.amount(),
                line.periodEndDate(),
                line.sortOrder());
    }
}
