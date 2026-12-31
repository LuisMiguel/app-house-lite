package com.apphouse.invoices.api.mapper;

import com.apphouse.invoices.api.dto.InvoiceDetailResponse;
import com.apphouse.invoices.api.dto.InvoiceLineResponse;
import com.apphouse.invoices.api.dto.InvoicePageResponse;
import com.apphouse.invoices.api.dto.InvoiceSummaryResponse;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoicePage;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Traduce entre modelos de dominio de facturas y DTOs de la API. Sin estado.
 */
@Component
public class InvoiceApiMapper {

    public InvoiceSummaryResponse toSummaryResponse(Invoice invoice) {
        return new InvoiceSummaryResponse(
                invoice.id(),
                invoice.supplier().code(),
                invoice.type().code(),
                invoice.invoiceNumber(),
                invoice.issueDate(),
                invoice.billingPeriodStart(),
                invoice.billingPeriodEnd(),
                invoice.totalAmount(),
                invoice.currency());
    }

    public InvoicePageResponse toPageResponse(InvoicePage page) {
        List<InvoiceSummaryResponse> content = page.content().stream()
                .map(this::toSummaryResponse)
                .toList();
        return new InvoicePageResponse(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    public InvoiceDetailResponse toDetailResponse(InvoiceDetail detail) {
        Invoice invoice = detail.invoice();
        List<InvoiceLineResponse> lines = detail.lines().stream()
                .map(this::toLineResponse)
                .toList();
        return new InvoiceDetailResponse(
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
                invoice.createdAt(),
                lines);
    }

    public InvoiceLineResponse toLineResponse(InvoiceLine line) {
        return new InvoiceLineResponse(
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
