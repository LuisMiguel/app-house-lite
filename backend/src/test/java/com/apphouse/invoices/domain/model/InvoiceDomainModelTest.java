package com.apphouse.invoices.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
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
        Invoice trimmed = withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, " F-1 ",
                " DOC-1 ", " Emisor ", " B12345678 ", "  ", " address ", null, null,
                null, null, null, ISSUE_DATE, BigDecimal.TEN, "EUR");
        assertThat(trimmed)
                .hasFieldOrPropertyWithValue("invoiceNumber", "F-1")
                .hasFieldOrPropertyWithValue("documentNumber", "DOC-1")
                .hasFieldOrPropertyWithValue("issuerName", "Emisor")
                .hasFieldOrPropertyWithValue("issuerTaxId", "B12345678")
                .hasFieldOrPropertyWithValue("holderName", null)
                .hasFieldOrPropertyWithValue("supplyAddress", "address")
                .hasFieldOrPropertyWithValue("contractedPlan", null);

        Invoice withId = withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                null, null, null, null, null, null, null, null, null, null,
                ISSUE_DATE, BigDecimal.TEN, "EUR").withId(1L);
        assertThat(withId.id()).isEqualTo(1L);

        assertThatThrownBy(() -> withFields(
                null, InvoiceType.ELECTRICITY, "F-1", null, null, null, null, null,
                null, null, null, null, null, ISSUE_DATE, BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, null, "F-1", null, null, null, null, null,
                null, null, null, null, null, ISSUE_DATE, BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, " ", null, null, null,
                null, null, null, null, null, null, null, ISSUE_DATE, BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "x".repeat(65), null,
                null, null, null, null, null, null, null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", "x".repeat(65),
                null, null, null, null, null, null, null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null,
                "x".repeat(256), null, null, null, null, null, null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null,
                "x".repeat(33), null, null, null, null, null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                "h".repeat(256), null, null, null, null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, "a".repeat(501), null, null, null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, "p".repeat(256), null, null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, null, "c".repeat(65), null, null, null, ISSUE_DATE,
                BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, null, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1),
                null, ISSUE_DATE, BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, null, null, null, null, -1, ISSUE_DATE, BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, null, null, null, null, null, null, BigDecimal.TEN, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, null, null, null, null, null, ISSUE_DATE, null, "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, null, null, null, null, null, ISSUE_DATE, BigDecimal.TEN, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> withFields(
                InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1", null, null, null,
                null, null, null, null, null, null, null, ISSUE_DATE, BigDecimal.TEN, "eur"))
                .isInstanceOf(IllegalArgumentException.class);

        String safe = withId.toString();
        assertThat(safe).contains("invoiceNumber=F-1").doesNotContain("address")
                .doesNotContain("Emisor").doesNotContain("B12345678");
    }

    @Test
    void invoiceCarriesNewAqualiaHeaderFieldsAndPreservesThemInCopies() {
        Invoice invoice = new Invoice(
                10L, 7L, InvoiceSupplier.AQUALIA, InvoiceType.WATER, "F-AGUA",
                "DOC-1", "FCC Aqualia", "A12345678", "Titular", "Calle 1, Puebla",
                null, "CONTRATO-1", null, null, LocalDate.of(2026, 10, 22),
                LocalDate.of(2026, 11, 22), 31, ISSUE_DATE, null, null, null, null, null,
                new BigDecimal("11.29"), new BigDecimal("65.07"), new BigDecimal("70.00"),
                "EUR", 1L, 2L, 3L, CREATED_AT);
        assertThat(invoice.withId(11L))
                .extracting(Invoice::id, Invoice::documentNumber, Invoice::issuerName,
                        Invoice::issuerTaxId, Invoice::paymentTotalAmount)
                .containsExactly(11L, "DOC-1", "FCC Aqualia", "A12345678",
                        new BigDecimal("70.00"));
        assertThat(invoice.withOrigin(8L, 4L, 5L, 6L, CREATED_AT))
                .extracting(Invoice::documentNumber, Invoice::paymentTotalAmount,
                        Invoice::ownerGroupId)
                .containsExactly("DOC-1", new BigDecimal("70.00"), 8L);
    }

    @Test
    void invoiceLineValidatesRequiredFieldsAndBuildsCopies() {
        InvoiceLine line = new InvoiceLine(
                null, null, InvoiceLineType.SUBTOTAL, " Concepto ", new BigDecimal("1.5"),
                new BigDecimal("2"), " kWh ", new BigDecimal("0.12"), new BigDecimal("10"),
                new BigDecimal("20"), new BigDecimal("21"), new BigDecimal("4.2"),
                new BigDecimal("24.2"), new BigDecimal("26"), ISSUE_DATE, 0);
        assertThat(line.concept()).isEqualTo("Concepto");
        assertThat(line.unit()).isEqualTo("kWh");
        assertThat(line.limitQuantity()).isEqualByComparingTo("1.5");
        assertThat(line.taxBaseAmount()).isEqualByComparingTo("20");
        assertThat(line.vatRate()).isEqualByComparingTo("21");
        assertThat(line.vatAmount()).isEqualByComparingTo("4.2");
        assertThat(line.totalAmount()).isEqualByComparingTo("26");
        assertThat(line.withInvoiceId(5L).invoiceId()).isEqualTo(5L);
        assertThat(line.withId(6L).id()).isEqualTo(6L);
        assertThat(line.withId(6L).taxBaseAmount()).isEqualByComparingTo("20");
        assertThat(line.toString()).contains("lineType=SUBTOTAL").doesNotContain("Concepto")
                .doesNotContain("20");
        assertThat(new InvoiceLine(
                null, null, InvoiceLineType.VAT, "IVA", null, null, "  ", null,
                BigDecimal.ZERO, null, BigDecimal.ZERO, null, BigDecimal.ONE, null, null, 0)
                .unit()).isNull();

        assertThatThrownBy(() -> line(
                null, "c", null, null, null, BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, " ", null, null, null, BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c".repeat(256), null, null, null, BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c", "u".repeat(33), null, null, BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c", null, new BigDecimal("-0.1"), null,
                BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c", null, new BigDecimal("100.1"), null,
                BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c", null, null, new BigDecimal("-0.1"),
                BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c", null, null, new BigDecimal("100.1"),
                BigDecimal.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c", null, null, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> line(
                InvoiceLineType.VAT, "c", null, null, null, BigDecimal.ONE, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void waterInvoiceDetailValidatesFieldsAndLimits() {
        WaterInvoiceDetail detail = new WaterInvoiceDetail(
                " 10/2026 ", " M-1 ", " 13 ", new BigDecimal("2.5"), " Contador ",
                new BigDecimal("100"), LocalDate.of(2026, 10, 1), new BigDecimal("110"),
                LocalDate.of(2026, 11, 1), new BigDecimal("10"), " Real ", 31,
                " Tarifa ", " Domestico ", " Vivienda ", 3, new BigDecimal("0.32"),
                new BigDecimal("1.10"));
        assertThat(detail)
                .extracting(WaterInvoiceDetail::billingPeriodLabel, WaterInvoiceDetail::meterNumber,
                        WaterInvoiceDetail::caliber, WaterInvoiceDetail::meterType,
                        WaterInvoiceDetail::readingType, WaterInvoiceDetail::tariff,
                        WaterInvoiceDetail::category, WaterInvoiceDetail::mainActivity)
                .containsExactly("10/2026", "M-1", "13", "Contador", "Real", "Tarifa",
                        "Domestico", "Vivienda");
        assertThat(detail.toString()).isEqualTo("WaterInvoiceDetail[present=true]");

        WaterInvoiceDetail blanks = new WaterInvoiceDetail(
                "  ", null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null);
        assertThat(blanks.billingPeriodLabel()).isNull();

        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, null, null, null, null, null, null, null, null, null,
                -1, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, -1, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                "x".repeat(129), null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, "m".repeat(65), null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, "c".repeat(33), null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, null, null, "t".repeat(65), null, null, null, null, null,
                null, null, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, null, null, null, null, null, null, null, null,
                "r".repeat(65), null, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, null, null, null, null, null, null, null, null, null,
                null, "t".repeat(129), null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, null, null, null, null, null, null, null, null, null,
                null, null, "c".repeat(129), null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WaterInvoiceDetail(
                null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, "a".repeat(256), null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void documentDraftsDetailAndParseResultValidateTheirState() {
        Invoice invoice = validInvoice();
        WaterInvoiceDetail waterDetail = new WaterInvoiceDetail(
                "10/2026", "M-1", null, null, null, null, null, null, null, null,
                null, 31, null, null, null, null, null, null);
        InvoiceLine line = line(
                InvoiceLineType.TOTAL_TO_PAY, "TOTAL A PAGAR", null, null, null,
                new BigDecimal("70.00"), 0);

        InvoiceDetail detail = new InvoiceDetail(invoice, null);
        assertThat(detail.lines()).isEmpty();
        assertThat(detail.waterDetail()).isNull();
        InvoiceDetail withWater = new InvoiceDetail(invoice, List.of(line), waterDetail);
        assertThat(withWater.waterDetail()).isSameAs(waterDetail);
        assertThat(withWater.lines()).containsExactly(line);
        assertThatThrownBy(() -> new InvoiceDetail(null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        InvoiceDraft draft = new InvoiceDraft(invoice, null, waterDetail);
        assertThat(draft.lines()).isEmpty();
        assertThat(draft.withInvoice(invoice.withId(3L)).invoice().id()).isEqualTo(3L);
        assertThat(draft.toString()).contains("lines=0").contains("waterDetail=true")
                .doesNotContain("Titular");
        assertThatThrownBy(() -> new InvoiceDraft(null, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class);

        InvoiceDocument document = new InvoiceDocument(List.of(draft));
        assertThat(document.invoices()).containsExactly(draft);
        assertThat(document.withInvoices(new ArrayList<>(List.of(draft))).invoices())
                .containsExactly(draft);
        assertThat(document.toString()).isEqualTo("InvoiceDocument[invoices=1]");
        assertThatThrownBy(() -> new InvoiceDocument(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceDocument(List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        AqualiaInvoiceParseResult success = AqualiaInvoiceParseResult.success(document);
        assertThat(success.isSuccess()).isTrue();
        assertThat(success.document()).isSameAs(document);
        assertThat(success.failureReason()).isNull();
        AqualiaInvoiceParseResult failure =
                AqualiaInvoiceParseResult.failure(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(failure.isSuccess()).isFalse();
        assertThat(failure.failureReason()).isEqualTo("NOT_AQUALIA_INVOICE");
        assertThat(failure.toString()).contains("NOT_AQUALIA_INVOICE");
        assertThatThrownBy(failure::document).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AqualiaInvoiceParseResult.success(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AqualiaInvoiceParseResult.failure(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void queryPageDetailResultAndPdfModelsValidateTheirState() {
        InvoiceQuery query = new InvoiceQuery(
                0, 20, " iberdrola ", " F-1 ", " doc-1 ", null, null);
        assertThat(query.supplier()).isEqualTo("IBERDROLA");
        assertThat(query.invoiceNumber()).isEqualTo("F-1");
        assertThat(query.documentNumber()).isEqualTo("DOC-1");
        assertThat(new InvoiceQuery(0, 100, "  ", "  ", "  ",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1)))
                .extracting(InvoiceQuery::supplier, InvoiceQuery::invoiceNumber,
                        InvoiceQuery::documentNumber)
                .containsExactly(null, null, null);
        assertThat(InvoiceQuery.firstPage("IBERDROLA", null, null, null, null))
                .isEqualTo(new InvoiceQuery(0, 20, "IBERDROLA", null, null, null, null));

        assertThatThrownBy(() -> new InvoiceQuery(-1, 20, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 0, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 101, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(
                0, 20, "x".repeat(33), null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(
                0, 20, null, "x".repeat(65), null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(
                0, 20, null, null, "x".repeat(65), null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InvoiceQuery(0, 20, null, null, null,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);

        InvoicePage page = new InvoicePage(null, 0, 20, 0, 0);
        assertThat(page.content()).isEmpty();
        assertThat(new InvoicePage(List.of(validInvoice()), 0, 20, 1, 1).content()).hasSize(1);

        InvoiceLine line = line(
                InvoiceLineType.VAT, "IVA", null, null, null, BigDecimal.ONE, 0);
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
        assertThat(AqualiaInvoiceFailureReasons.all()).hasSize(7)
                .contains(AqualiaInvoiceFailureReasons.NO_PDF_ATTACHMENT,
                        AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE,
                        AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE,
                        AqualiaInvoiceFailureReasons.PDF_PASSWORD_REQUIRED,
                        AqualiaInvoiceFailureReasons.PDF_PASSWORD_INVALID,
                        AqualiaInvoiceFailureReasons.PROCESSOR_PASSWORD_UNAVAILABLE,
                        AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
        assertThat(InvoiceSupplier.IBERDROLA.code()).isEqualTo("IBERDROLA");
        assertThat(InvoiceSupplier.AQUALIA.code()).isEqualTo("AQUALIA");
        assertThat(InvoiceType.ELECTRICITY.code()).isEqualTo("ELECTRICITY");
        assertThat(InvoiceType.WATER.code()).isEqualTo("WATER");
        assertThat(InvoiceType.WASTE.code()).isEqualTo("WASTE");
        assertThat(InvoiceLineType.values()).hasSize(24);
        assertThat(InvoiceLineType.WATER_CONSUMPTION.code()).isEqualTo("WATER_CONSUMPTION");
        assertThat(InvoiceLineType.METER_CANON.code()).isEqualTo("METER_CANON");
        assertThat(InvoiceLineType.SUPPLY_CONNECTION.code()).isEqualTo("SUPPLY_CONNECTION");
        assertThat(InvoiceLineType.WATER_SUBTOTAL.code()).isEqualTo("WATER_SUBTOTAL");
        assertThat(InvoiceLineType.WATER_VAT.code()).isEqualTo("WATER_VAT");
        assertThat(InvoiceLineType.WATER_TOTAL.code()).isEqualTo("WATER_TOTAL");
        assertThat(InvoiceLineType.WASTE_COLLECTION.code()).isEqualTo("WASTE_COLLECTION");
        assertThat(InvoiceLineType.WASTE_TOTAL.code()).isEqualTo("WASTE_TOTAL");
        assertThat(InvoiceLineType.TOTAL_TO_PAY.code()).isEqualTo("TOTAL_TO_PAY");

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

    private static Invoice withFields(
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
            LocalDate billingPeriodStart,
            LocalDate billingPeriodEnd,
            Integer billedDays,
            LocalDate issueDate,
            BigDecimal totalAmount,
            String currency) {
        return new Invoice(
                null, 7L, supplier, type, invoiceNumber, documentNumber, issuerName,
                issuerTaxId, holderName, supplyAddress, contractedPlan, contractNumber,
                null, null, billingPeriodStart, billingPeriodEnd, billedDays, issueDate,
                null, null, null, null, null, null, totalAmount, null, currency,
                1L, 2L, 3L, CREATED_AT);
    }

    private static InvoiceLine line(
            InvoiceLineType type,
            String concept,
            String unit,
            BigDecimal discountPercent,
            BigDecimal vatRate,
            BigDecimal amount,
            int sortOrder) {
        return new InvoiceLine(
                null, null, type, concept, null, null, unit, null, discountPercent, null,
                vatRate, null, amount, null, null, sortOrder);
    }

    private static Invoice validInvoice() {
        return new Invoice(
                null, 7L, InvoiceSupplier.IBERDROLA, InvoiceType.ELECTRICITY, "F-1",
                "DOC-1", "Emisor", "B12345678", "Titular", "Calle 1", "Plan", "C-1",
                new BigDecimal("8"), new BigDecimal("8"),
                LocalDate.of(2026, 10, 22), LocalDate.of(2026, 11, 22), 31, ISSUE_DATE,
                LocalDate.of(2026, 12, 3), new BigDecimal("44.51"), new BigDecimal("-0.44"),
                new BigDecimal("0.77"), new BigDecimal("8.94"), new BigDecimal("11.29"),
                new BigDecimal("65.07"), new BigDecimal("65.07"), "EUR", 1L, 2L, 3L,
                CREATED_AT);
    }
}
