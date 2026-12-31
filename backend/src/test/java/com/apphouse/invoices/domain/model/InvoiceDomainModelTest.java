package com.apphouse.invoices.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class InvoiceDomainModelTest {

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 11, 25);
    private static final Instant CREATED_AT = Instant.parse("2026-12-30T10:00:00Z");

    @Test
    void invoiceValidatesRequiredFieldsAndLimits() {
        Invoice invoice = validInvoice();
        assertThat(invoice.withOrigin(7L, 1L, 2L, 3L, CREATED_AT))
                .extracting(Invoice::ownerGroupId, Invoice::sourceMessageId,
                        Invoice::sourceAttachmentId, Invoice::sourceFilterId, Invoice::createdAt)
                .containsExactly(7L, 1L, 2L, 3L, CREATED_AT);
        assertThat(invoice.withOrigin(7L, 1L, 2L, 3L, CREATED_AT).withId(4L).id())
                .isEqualTo(4L);
        assertThat(new Invoice(
                4L, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, " F-1 ",
                "  ", " address ", null, null, null, null, null, null, null, ISSUE_DATE,
                null, null, null, null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .hasFieldOrPropertyWithValue("invoiceNumber", "F-1")
                .hasFieldOrPropertyWithValue("holderName", null)
                .hasFieldOrPropertyWithValue("supplyAddress", "address")
                .hasFieldOrPropertyWithValue("contractedPlan", null);

        Invoice withId = new Invoice(
                1L, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, null, null, null, null, null, 0, ISSUE_DATE,
                null, null, null, null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT);
        assertThat(withId.id()).isEqualTo(1L);

        assertThatThrownBy(() -> new Invoice(
                null, 7L, null, InvoiceType.ELECTRICITY, "F-1", null, null, null, null, null,
                null, null, null, null, ISSUE_DATE, null, null, null, null, null, null,
                BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, null, "F-1", null, null, null, null, null,
                null, null, null, null, ISSUE_DATE, null, null, null, null, null, null,
                BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, " ", null, null,
                null, null, null, null, null, null, null, ISSUE_DATE, null, null, null, null,
                null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "x".repeat(65),
                null, null, null, null, null, null, null, null, null, ISSUE_DATE, null, null,
                null, null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                "h".repeat(256), null, null, null, null, null, null, null, null, ISSUE_DATE,
                null, null, null, null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, "a".repeat(501), null, null, null, null, null, null, null, ISSUE_DATE,
                null, null, null, null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, "p".repeat(256), null, null, null, null, null, null, ISSUE_DATE,
                null, null, null, null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, "c".repeat(65), null, null, null, null, null, ISSUE_DATE,
                null, null, null, null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, null, null, null, LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 11, 1), null, ISSUE_DATE, null, null, null, null, null, null,
                BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, null, null, null, null, null, -1, ISSUE_DATE, null, null, null,
                null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, BigDecimal.TEN, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, null, null, null, null, null, null, ISSUE_DATE, null, null,
                null, null, null, null, null, "EUR", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, null, null, null, null, null, null, ISSUE_DATE, null, null,
                null, null, null, null, BigDecimal.TEN, "eur", 1L, 2L, 3L, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);

        String safe = withId.toString();
        assertThat(safe).contains("invoiceNumber=F-1").doesNotContain("address");
    }

    @Test
    void invoiceLineValidatesRequiredFieldsAndBuildsCopies() {
        InvoiceLine line = new InvoiceLine(
                null, null, InvoiceLineType.SUBTOTAL, " Concepto ", new BigDecimal("1.5"),
                " kWh ", new BigDecimal("0.12"), new BigDecimal("10"), new BigDecimal("20"),
                ISSUE_DATE, 0);
        assertThat(line.concept()).isEqualTo("Concepto");
        assertThat(line.unit()).isEqualTo("kWh");
        assertThat(line.withInvoiceId(5L).invoiceId()).isEqualTo(5L);
        assertThat(line.withId(6L).id()).isEqualTo(6L);
        assertThat(line.toString()).contains("lineType=SUBTOTAL").doesNotContain("Concepto")
                .doesNotContain("20");
        assertThat(new InvoiceLine(
                null, null, InvoiceLineType.VAT, "IVA", null, "  ", null, null,
                BigDecimal.ZERO, null, 0).unit()).isNull();

        assertThatThrownBy(() -> new InvoiceLine(
                null, null, null, "c", null, null, null, null, BigDecimal.ONE, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceLine(
                null, null, InvoiceLineType.VAT, " ", null, null, null, null, BigDecimal.ONE,
                null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceLine(
                null, null, InvoiceLineType.VAT, "c".repeat(256), null, null, null, null,
                BigDecimal.ONE, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceLine(
                null, null, InvoiceLineType.VAT, "c", null, "u".repeat(33), null, null,
                BigDecimal.ONE, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceLine(
                null, null, InvoiceLineType.VAT, "c", null, null, null, new BigDecimal("-0.1"),
                BigDecimal.ONE, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceLine(
                null, null, InvoiceLineType.VAT, "c", null, null, null, new BigDecimal("100.1"),
                BigDecimal.ONE, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceLine(
                null, null, InvoiceLineType.VAT, "c", null, null, null, null, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceLine(
                null, null, InvoiceLineType.VAT, "c", null, null, null, null, BigDecimal.ONE,
                null, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void queryPageDetailResultAndPdfModelsValidateTheirState() {
        InvoiceQuery query = new InvoiceQuery(0, 20, " iberdrola ", " F-1 ", null, null);
        assertThat(query.supplier()).isEqualTo("IBERDROLA");
        assertThat(query.invoiceNumber()).isEqualTo("F-1");
        assertThat(new InvoiceQuery(0, 100, "  ", "  ",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1)))
                .extracting(InvoiceQuery::supplier, InvoiceQuery::invoiceNumber)
                .containsExactly(null, null);
        assertThat(InvoiceQuery.firstPage("IBERDROLA", null, null, null))
                .isEqualTo(new InvoiceQuery(0, 20, "IBERDROLA", null, null, null));

        assertThatThrownBy(() -> new InvoiceQuery(-1, 20, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 0, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 101, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 20, "x".repeat(33), null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 20, null, "x".repeat(65), null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 20, null, null,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);

        InvoicePage page = new InvoicePage(null, 0, 20, 0, 0);
        assertThat(page.content()).isEmpty();
        assertThat(new InvoicePage(List.of(validInvoice()), 0, 20, 1, 1).content()).hasSize(1);

        InvoiceDetail detail = new InvoiceDetail(validInvoice(), null);
        assertThat(detail.lines()).isEmpty();
        assertThat(new InvoiceDetail(validInvoice(), List.of())).isNotNull();
        assertThatThrownBy(() -> new InvoiceDetail(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        InvoiceLine line = new InvoiceLine(
                null, null, InvoiceLineType.VAT, "IVA", null, null, null, null,
                BigDecimal.ONE, null, 0);
        IberdrolaInvoiceParseResult success =
                IberdrolaInvoiceParseResult.success(validInvoice(), List.of(line));
        assertThat(success.isSuccess()).isTrue();
        assertThat(success.invoice()).isEqualTo(validInvoice());
        assertThat(success.lines()).containsExactly(line);
        assertThat(success.failureReason()).isNull();
        IberdrolaInvoiceParseResult failure =
                IberdrolaInvoiceParseResult.failure("NOT_IBERDROLA_INVOICE");
        assertThat(failure.isSuccess()).isFalse();
        assertThat(failure.failureReason()).isEqualTo("NOT_IBERDROLA_INVOICE");
        assertThatThrownBy(failure::invoice).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(failure::lines).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> IberdrolaInvoiceParseResult.success(null, List.of(line)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> IberdrolaInvoiceParseResult.success(
                validInvoice(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> IberdrolaInvoiceParseResult.failure(" "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(IberdrolaInvoiceFailureReasons.all()).hasSize(7)
                .contains(IberdrolaInvoiceFailureReasons.NO_PDF_ATTACHMENT,
                        IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE,
                        IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE,
                        IberdrolaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED,
                        IberdrolaInvoiceFailureReasons.PDF_PASSWORD_INVALID,
                        IberdrolaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE,
                        IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
        assertThat(InvoiceSupplier.IBERDROLA.code()).isEqualTo("IBERDROLA");
        assertThat(InvoiceType.ELECTRICITY.code()).isEqualTo("ELECTRICITY");
        assertThat(InvoiceLineType.values()).hasSize(15);

        PdfTextLine textLine = new PdfTextLine(1, 10.0, 20.0, "texto");
        assertThat(textLine.text()).isEqualTo("texto");
        assertThatThrownBy(() -> new PdfTextLine(0, 1, 1, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PdfTextLine(1, Double.NaN, 1, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PdfTextLine(1, 1, Double.POSITIVE_INFINITY, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PdfTextLine(1, 1, 1, null))
                .isInstanceOf(IllegalArgumentException.class);

        PdfReadResult ready = PdfReadResult.ready(List.of(textLine));
        assertThat(ready.isReady()).isTrue();
        assertThat(ready.status()).isEqualTo(PdfReadStatus.READY);
        assertThat(PdfReadResult.passwordRequired().status())
                .isEqualTo(PdfReadStatus.PASSWORD_REQUIRED);
        assertThat(PdfReadResult.passwordInvalid().status())
                .isEqualTo(PdfReadStatus.PASSWORD_INVALID);
        assertThat(PdfReadResult.textUnavailable().status())
                .isEqualTo(PdfReadStatus.TEXT_UNAVAILABLE);
        assertThatThrownBy(() -> new PdfReadResult(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PdfReadResult.ready(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PdfReadResult(
                PdfReadStatus.PASSWORD_REQUIRED, List.of(textLine)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new PdfReadResult(PdfReadStatus.TEXT_UNAVAILABLE, null).lines()).isEmpty();

        InvoiceNotFoundException notFound = new InvoiceNotFoundException("missing");
        assertThat(notFound.getMessage()).isEqualTo("missing");
        assertThat(new InvalidInvoiceException("invalid").getMessage()).isEqualTo("invalid");
    }

    private static Invoice validInvoice() {
        return new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                "Titular", "Calle 1", "Plan", "C-1", new BigDecimal("8"), new BigDecimal("8"),
                LocalDate.of(2026, 10, 22), LocalDate.of(2026, 11, 22), 31, ISSUE_DATE,
                LocalDate.of(2026, 12, 3), new BigDecimal("44.51"), new BigDecimal("-0.44"),
                new BigDecimal("0.77"), new BigDecimal("8.94"), new BigDecimal("11.29"),
                new BigDecimal("65.07"), "EUR", 1L, 2L, 3L, CREATED_AT);
    }
}
