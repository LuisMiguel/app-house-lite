package com.apphouse.invoices.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.invoices.api.dto.InvoiceDetailResponse;
import com.apphouse.invoices.api.dto.InvoiceLineResponse;
import com.apphouse.invoices.api.dto.InvoicePageResponse;
import com.apphouse.invoices.api.dto.InvoiceSummaryResponse;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class InvoiceApiMapperTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-30T10:00:00Z");
    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 11, 25);

    private final InvoiceApiMapper mapper = new InvoiceApiMapper();

    @Test
    void mapsSummaryAndPage() {
        Invoice invoice = invoice(7L);

        InvoiceSummaryResponse summary = mapper.toSummaryResponse(invoice);
        InvoicePageResponse page = mapper.toPageResponse(
                new InvoicePage(List.of(invoice), 1, 5, 6, 2));

        assertThat(summary.id()).isEqualTo(7L);
        assertThat(summary.supplierCode()).isEqualTo("IBERDROLA");
        assertThat(summary.invoiceType()).isEqualTo("ELECTRICITY");
        assertThat(summary.invoiceNumber()).isEqualTo("INV-1");
        assertThat(summary.issueDate()).isEqualTo(ISSUE_DATE);
        assertThat(summary.billingPeriodStart()).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(summary.billingPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(summary.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(summary.currency()).isEqualTo("EUR");
        assertThat(page.content()).hasSize(1);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(5);
        assertThat(page.totalElements()).isEqualTo(6);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(new InvoicePageResponse(null, 0, 20, 0, 0).content()).isEmpty();
    }

    @Test
    void mapsDetailWithAllHeaderFieldsExceptSourcesAndAllLineFields() {
        Invoice invoice = invoice(7L);
        InvoiceLine line = new InvoiceLine(
                11L,
                7L,
                InvoiceLineType.VAT,
                "IVA",
                null,
                new BigDecimal("31"),
                "%",
                new BigDecimal("0.163604"),
                new BigDecimal("21"),
                null,
                null,
                null,
                new BigDecimal("11.29"),
                null,
                LocalDate.of(2026, 11, 22),
                3);

        InvoiceDetailResponse detail = mapper.toDetailResponse(
                new InvoiceDetail(invoice, List.of(line)));

        assertThat(detail.id()).isEqualTo(7L);
        assertThat(detail.ownerGroupId()).isEqualTo(99L);
        assertThat(detail.supplierCode()).isEqualTo("IBERDROLA");
        assertThat(detail.invoiceType()).isEqualTo("ELECTRICITY");
        assertThat(detail.invoiceNumber()).isEqualTo("INV-1");
        assertThat(detail.holderName()).isEqualTo("TITULAR");
        assertThat(detail.supplyAddress()).isEqualTo("DIRECCION");
        assertThat(detail.contractedPlan()).isEqualTo("PLAN");
        assertThat(detail.contractNumber()).isEqualTo("CONT-1");
        assertThat(detail.peakPowerKw()).isEqualByComparingTo("8");
        assertThat(detail.valleyPowerKw()).isEqualByComparingTo("8");
        assertThat(detail.billingPeriodStart()).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(detail.billingPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(detail.billedDays()).isEqualTo(31);
        assertThat(detail.issueDate()).isEqualTo(ISSUE_DATE);
        assertThat(detail.expectedPaymentDate()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(detail.energyAmount()).isEqualByComparingTo("44.51");
        assertThat(detail.energyDiscountAmount()).isEqualByComparingTo("-0.44");
        assertThat(detail.regulatedChargesAmount()).isEqualByComparingTo("0.77");
        assertThat(detail.servicesOtherAmount()).isEqualByComparingTo("8.94");
        assertThat(detail.vatAmount()).isEqualByComparingTo("11.29");
        assertThat(detail.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(detail.currency()).isEqualTo("EUR");
        assertThat(detail.createdAt()).isEqualTo(CREATED_AT);
        assertThat(detail.lines()).hasSize(1);
        InvoiceLineResponse lineResponse = detail.lines().get(0);
        assertThat(lineResponse.id()).isEqualTo(11L);
        assertThat(lineResponse.invoiceId()).isEqualTo(7L);
        assertThat(lineResponse.lineType()).isEqualTo("VAT");
        assertThat(lineResponse.concept()).isEqualTo("IVA");
        assertThat(lineResponse.quantity()).isEqualByComparingTo("31");
        assertThat(lineResponse.unit()).isEqualTo("%");
        assertThat(lineResponse.unitPrice()).isEqualByComparingTo("0.163604");
        assertThat(lineResponse.discountPercent()).isEqualByComparingTo("21");
        assertThat(lineResponse.amount()).isEqualByComparingTo("11.29");
        assertThat(lineResponse.periodEndDate()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(lineResponse.sortOrder()).isEqualTo(3);
        assertThat(new InvoiceDetailResponse(
                null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null).lines())
                .isEmpty();
    }

    private static Invoice invoice(Long id) {
        return new Invoice(
                id,
                99L,
                InvoiceSupplier.IBERDROLA,
                InvoiceType.ELECTRICITY,
                "INV-1",
                null,
                null,
                null,
                "TITULAR",
                "DIRECCION",
                "PLAN",
                "CONT-1",
                new BigDecimal("8"),
                new BigDecimal("8"),
                LocalDate.of(2026, 10, 22),
                LocalDate.of(2026, 11, 22),
                31,
                ISSUE_DATE,
                LocalDate.of(2026, 12, 3),
                new BigDecimal("44.51"),
                new BigDecimal("-0.44"),
                new BigDecimal("0.77"),
                new BigDecimal("8.94"),
                new BigDecimal("11.29"),
                new BigDecimal("65.07"),
                null,
                "EUR",
                1L,
                2L,
                3L,
                CREATED_AT);
    }
}
