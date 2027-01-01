package com.apphouse.invoices.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.invoices.domain.model.AqualiaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.AqualiaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDocument;
import com.apphouse.invoices.domain.model.InvoiceDraft;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.model.WaterInvoiceDetail;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AqualiaBillParserTest {

    private final AqualiaBillParser parser = new AqualiaBillParser();

    @Test
    void parsesDocumentExtractingHeaderWaterDetailBlocksConceptsAndBothInvoices() {
        AqualiaInvoiceParseResult result = parser.parse(baseLines());

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.failureReason()).isNull();
        InvoiceDocument document = result.document();
        assertThat(document.invoices()).hasSize(2);

        InvoiceDraft waterDraft = document.invoices().get(0);
        Invoice water = waterDraft.invoice();
        assertThat(water.id()).isNull();
        assertThat(water.ownerGroupId()).isNull();
        assertThat(water.supplier()).isEqualTo(InvoiceSupplier.AQUALIA);
        assertThat(water.type()).isEqualTo(InvoiceType.WATER);
        assertThat(water.invoiceNumber()).isEqualTo("AGUA-1");
        assertThat(water.documentNumber()).isEqualTo("DOC-1");
        assertThat(water.issuerName()).isEqualTo("FCC Aqualia, S.A.");
        assertThat(water.issuerTaxId()).isEqualTo("A00000001");
        assertThat(water.holderName()).isEqualTo("TITULAR ANONIMO DE PRUEBA");
        assertThat(water.supplyAddress())
                .isEqualTo("CALLE EJEMPLO 135, Ejemplo 28000 Madrid");
        assertThat(water.contractNumber()).isEqualTo("99999-1/1 - 000000");
        assertThat(water.billedDays()).isEqualTo(87);
        assertThat(water.issueDate()).isEqualTo(LocalDate.of(2026, 9, 18));
        assertThat(water.vatAmount()).isEqualByComparingTo("2.54");
        assertThat(water.totalAmount()).isEqualByComparingTo("24.40");
        assertThat(water.paymentTotalAmount()).isEqualByComparingTo("68.40");
        assertThat(water.currency()).isEqualTo("EUR");
        assertThat(water.sourceMessageId()).isNull();
        assertThat(water.createdAt()).isNull();

        WaterInvoiceDetail waterDetail = waterDraft.waterDetail();
        assertThat(waterDetail).isNotNull();
        assertThat(waterDetail.billingPeriodLabel())
                .isEqualTo("263 JULIO / SEPTIEMBRE 2026");
        assertThat(waterDetail.meterNumber()).isEqualTo("H22VA000001");
        assertThat(waterDetail.caliber()).isEqualTo("13");
        assertThat(waterDetail.maxFlowM3h()).isEqualByComparingTo("2.5");
        assertThat(waterDetail.meterType()).isEqualTo("INDIVIDUAL NORMAL");
        assertThat(waterDetail.previousReading()).isEqualByComparingTo("10");
        assertThat(waterDetail.previousReadingDate()).isEqualTo(LocalDate.of(2026, 5, 18));
        assertThat(waterDetail.currentReading()).isEqualByComparingTo("20");
        assertThat(waterDetail.currentReadingDate()).isEqualTo(LocalDate.of(2026, 8, 13));
        assertThat(waterDetail.consumptionM3()).isEqualByComparingTo("10");
        assertThat(waterDetail.readingType()).isEqualTo("REAL");
        assertThat(waterDetail.billedDays()).isEqualTo(87);
        assertThat(waterDetail.tariff()).isEqualTo("DOMESTICA");
        assertThat(waterDetail.category()).isEqualTo("UNICA");
        assertThat(waterDetail.mainActivity()).isEqualTo("DOMESTICA");
        assertThat(waterDetail.users()).isEqualTo(1);
        assertThat(waterDetail.averageDailyConsumptionM3()).isEqualByComparingTo("0");
        assertThat(waterDetail.averageDailyAmount()).isEqualByComparingTo("0.78");

        List<InvoiceLine> waterLines = waterDraft.lines();
        assertThat(waterLines).extracting(InvoiceLine::lineType).containsExactly(
                InvoiceLineType.WATER_CONSUMPTION,
                InvoiceLineType.METER_CANON,
                InvoiceLineType.SUPPLY_CONNECTION,
                InvoiceLineType.WATER_SUBTOTAL,
                InvoiceLineType.WATER_VAT,
                InvoiceLineType.WATER_TOTAL,
                InvoiceLineType.TOTAL_TO_PAY);
        assertThat(waterLines).extracting(InvoiceLine::sortOrder)
                .containsExactly(0, 1, 2, 3, 4, 5, 6);
        InvoiceLine block = waterLines.get(0);
        assertThat(block.concept()).isEqualTo("CONSUMO DE AGUA");
        assertThat(block.limitQuantity()).isEqualByComparingTo("15");
        assertThat(block.quantity()).isEqualByComparingTo("15");
        assertThat(block.unit()).isEqualTo("m3");
        assertThat(block.unitPrice()).isEqualByComparingTo("1.2433");
        assertThat(block.taxBaseAmount()).isEqualByComparingTo("18.65");
        assertThat(block.vatRate()).isEqualByComparingTo("10");
        assertThat(block.vatAmount()).isEqualByComparingTo("1.87");
        assertThat(block.amount()).isEqualByComparingTo("18.65");
        assertThat(block.totalAmount()).isEqualByComparingTo("20.52");
        InvoiceLine canon = waterLines.get(1);
        assertThat(canon.concept()).isEqualTo("CANON DE CONTADOR");
        assertThat(canon.taxBaseAmount()).isEqualByComparingTo("1.34");
        assertThat(canon.vatRate()).isEqualByComparingTo("21");
        assertThat(canon.vatAmount()).isEqualByComparingTo("0.28");
        assertThat(canon.totalAmount()).isEqualByComparingTo("1.62");
        InvoiceLine connection = waterLines.get(2);
        assertThat(connection.concept()).isEqualTo("ACOMETIDA ABASTECIMIENTO");
        assertThat(connection.amount()).isEqualByComparingTo("1.87");
        assertThat(connection.totalAmount()).isEqualByComparingTo("2.26");
        assertThat(waterLines.get(3).amount()).isEqualByComparingTo("21.86");
        assertThat(waterLines.get(4).amount()).isEqualByComparingTo("2.54");
        assertThat(waterLines.get(5).amount()).isEqualByComparingTo("24.40");
        assertThat(waterLines.get(6).lineType()).isEqualTo(InvoiceLineType.TOTAL_TO_PAY);
        assertThat(waterLines.get(6).amount()).isEqualByComparingTo("68.40");

        InvoiceDraft wasteDraft = document.invoices().get(1);
        Invoice waste = wasteDraft.invoice();
        assertThat(waste.supplier()).isEqualTo(InvoiceSupplier.AQUALIA);
        assertThat(waste.type()).isEqualTo(InvoiceType.WASTE);
        assertThat(waste.invoiceNumber()).isEqualTo("BASURA-1");
        assertThat(waste.documentNumber()).isEqualTo("DOC-1");
        assertThat(waste.issuerName()).isEqualTo("Excmo. Ayto. de Ejemplo");
        assertThat(waste.issuerTaxId()).isEqualTo("P0000000A");
        assertThat(waste.holderName()).isEqualTo("TITULAR ANONIMO DE PRUEBA");
        assertThat(waste.supplyAddress())
                .isEqualTo("CALLE EJEMPLO 135, Ejemplo 28000 Madrid");
        assertThat(waste.contractNumber()).isEqualTo("99999-1/1 - 000000");
        assertThat(waste.issueDate()).isEqualTo(LocalDate.of(2026, 9, 18));
        assertThat(waste.vatAmount()).isEqualByComparingTo("0");
        assertThat(waste.totalAmount()).isEqualByComparingTo("44.00");
        assertThat(waste.paymentTotalAmount()).isEqualByComparingTo("68.40");
        assertThat(wasteDraft.waterDetail()).isNull();
        assertThat(wasteDraft.lines()).extracting(InvoiceLine::lineType)
                .containsExactly(InvoiceLineType.WASTE_COLLECTION, InvoiceLineType.WASTE_TOTAL);
        InvoiceLine wasteCollection = wasteDraft.lines().get(0);
        assertThat(wasteCollection.concept()).isEqualTo("BASURA");
        assertThat(wasteCollection.taxBaseAmount()).isEqualByComparingTo("44.00");
        assertThat(wasteCollection.vatRate()).isEqualByComparingTo("0");
        assertThat(wasteCollection.vatAmount()).isEqualByComparingTo("0");
        assertThat(wasteCollection.amount()).isEqualByComparingTo("44.00");
        assertThat(wasteCollection.totalAmount()).isEqualByComparingTo("44.00");
        assertThat(wasteDraft.lines().get(1).amount()).isEqualByComparingTo("44.00");
    }

    @Test
    void isTolerantToAccentsCaseSpacingAndSpanishLongDates() {
        List<PdfTextLine> lines = withFragment(
                baseLines(), 1, 50, 180, "FECHA DE EMISION: 18 de septiembre de 2026");

        AqualiaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.document().invoices()).allSatisfy(draft ->
                assertThat(draft.invoice().issueDate()).isEqualTo(LocalDate.of(2026, 9, 18)));
    }

    @Test
    void stripsTrailingPunctuationFromIssuerNames() {
        List<PdfTextLine> lines = replaceText(
                replaceText(baseLines(),
                        "FCC Aqualia, S.A. A00000001", "Aqualia, S.A.,A00000001"),
                "Excmo. Ayto. de Ejemplo P0000000A", "Ayuntamiento de X;P0000000A");

        InvoiceDocument document = parser.parse(lines).document();

        assertThat(document.invoices().get(0).invoice().issuerName())
                .isEqualTo("Aqualia, S.A.");
        assertThat(document.invoices().get(1).invoice().issuerName())
                .isEqualTo("Ayuntamiento de X");

        List<PdfTextLine> colonLines = replaceText(
                baseLines(), "FCC Aqualia, S.A. A00000001", "Aqualia:A00000001");
        assertThat(parser.parse(colonLines).document().invoices().get(0).invoice()
                .issuerName()).isEqualTo("Aqualia");
    }

    @Test
    void parsesUnicodeLabelsAndCaseVariants() {
        List<PdfTextLine> lines = replaceText(
                replaceText(
                        replaceText(baseLines(),
                                "FCC Aqualia, S.A. Factura Nº: AGUA-1",
                                "FCC Aqualia, S.A. Factura N.º: AGUA-1"),
                        "Excmo. Ayto. de Ejemplo Factura Nº: BASURA-1",
                        "Excmo. Ayto. de Ejemplo Factura N°: BASURA-1"),
                "DATOS DEL CONTRATO Nº 99999-1/1 - 000000",
                "DATOS DEL CONTRATO n.º: 99999-1/1 - 000000");
        lines = replaceText(lines,
                "ACTIVIDAD PPAL.: DOMESTICA USUARIOS: 1",
                "ACTIVIDAD PPAL.: ACTIVIDAD CON Ñ Y ACENTOS USUARIOS: 12");

        InvoiceDocument document = parser.parse(lines).document();

        assertThat(document.invoices().get(0).invoice().invoiceNumber())
                .isEqualTo("AGUA-1");
        assertThat(document.invoices().get(1).invoice().invoiceNumber())
                .isEqualTo("BASURA-1");
        assertThat(document.invoices().get(0).invoice().contractNumber())
                .isEqualTo("99999-1/1 - 000000");
        WaterInvoiceDetail detail = document.invoices().get(0).waterDetail();
        assertThat(detail.mainActivity()).isEqualTo("ACTIVIDAD CON Ñ Y ACENTOS");
        assertThat(detail.users()).isEqualTo(12);
    }

    @Test
    void extractsUsersFromSeparateFragment() {
        List<PdfTextLine> lines = replaceText(baseLines(),
                "ACTIVIDAD PPAL.: DOMESTICA USUARIOS: 1",
                "ACTIVIDAD PPAL.: DOMESTICA");
        lines = withFragment(lines, 1, 300, 400, "USUARIOS 5");

        InvoiceDocument document = parser.parse(lines).document();

        assertThat(document.invoices().get(0).waterDetail().mainActivity())
                .isEqualTo("DOMESTICA");
        assertThat(document.invoices().get(0).waterDetail().users()).isEqualTo(5);
    }

    @Test
    void handlesLongRepeatedSpacesAndLongActivities() {
        String longSpaces = " ".repeat(4000);
        List<PdfTextLine> lines = replaceText(baseLines(),
                "FCC Aqualia, S.A. Factura Nº: AGUA-1",
                "FCC Aqualia, S.A. Factura" + longSpaces + "Nº: AGUA-1");
        lines = replaceText(lines,
                "Excmo. Ayto. de Ejemplo Factura Nº: BASURA-1",
                "Excmo. Ayto. de Ejemplo Factura" + longSpaces + "N°: BASURA-1");
        lines = replaceText(lines,
                "DATOS DEL CONTRATO Nº 99999-1/1 - 000000",
                "DATOS DEL CONTRATO N" + longSpaces + "°" + longSpaces
                        + "99999-1/1 - 000000");
        lines = replaceText(lines,
                "ACTIVIDAD PPAL.: DOMESTICA USUARIOS: 1",
                "ACTIVIDAD PPAL.: Actividad muy larga" + longSpaces
                        + "con espacios repetidos   usuarios: 7");

        InvoiceDocument document = parser.parse(lines).document();

        assertThat(document.invoices().get(0).invoice().invoiceNumber())
                .isEqualTo("AGUA-1");
        assertThat(document.invoices().get(1).invoice().invoiceNumber())
                .isEqualTo("BASURA-1");
        assertThat(document.invoices().get(0).invoice().contractNumber())
                .isEqualTo("99999-1/1 - 000000");
        WaterInvoiceDetail detail = document.invoices().get(0).waterDetail();
        assertThat(detail.mainActivity())
                .isEqualTo("Actividad muy larga con espacios repetidos");
        assertThat(detail.users()).isEqualTo(7);
    }

    @Test
    void handlesLongTokenizedActivityUpToMaximumLengthWithUsersSuffix() {
        String words = "A ".repeat(125);
        List<PdfTextLine> lines = replaceText(baseLines(),
                "ACTIVIDAD PPAL.: DOMESTICA USUARIOS: 1",
                "ACTIVIDAD PPAL.: " + words + "USUARIOS: 9");

        InvoiceDocument document = parser.parse(lines).document();

        WaterInvoiceDetail detail = document.invoices().get(0).waterDetail();
        assertThat(detail.mainActivity()).isEqualTo(words.trim());
        assertThat(detail.mainActivity()).hasSize(249);
        assertThat(detail.users()).isEqualTo(9);
    }

    @Test
    void usesLastUsersSuffixAndRequiresWhitespaceBeforeKeyword() {
        List<PdfTextLine> lines = replaceText(baseLines(),
                "ACTIVIDAD PPAL.: DOMESTICA USUARIOS: 1",
                "ACTIVIDAD PPAL.: DOMESTICA USUARIOS ANTIGUOS   USUARIOS: 4");

        WaterInvoiceDetail detail = parser.parse(lines).document().invoices().get(0).waterDetail();

        assertThat(detail.mainActivity()).isEqualTo("DOMESTICA USUARIOS ANTIGUOS");
        assertThat(detail.users()).isEqualTo(4);

        List<PdfTextLine> gluedLines = withFragment(replaceText(baseLines(),
                "ACTIVIDAD PPAL.: DOMESTICA USUARIOS: 1",
                "ACTIVIDAD PPAL.: DOMESTICAusuarios: 6"), 1, 300, 400, "USUARIOS 6");

        WaterInvoiceDetail gluedDetail = parser.parse(gluedLines).document()
                .invoices().get(0).waterDetail();

        assertThat(gluedDetail.mainActivity()).isEqualTo("DOMESTICAusuarios: 6");
        assertThat(gluedDetail.users()).isEqualTo(6);
    }

    @Test
    void returnsPdfTextUnavailableWhenThereAreNoUsefulLines() {
        assertThat(parser.parse(null).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        assertThat(parser.parse(List.of()).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        assertThat(parser.parse(List.of(new PdfTextLine(1, 10, 10, "   "))).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
    }

    @Test
    void returnsNotAqualiaWhenDocumentIsNotFromAqualiaOrIsIncomplete() {
        assertThat(parser.parse(List.of(new PdfTextLine(1, 10, 10, "Factura Iberdrola")))
                .failureReason()).isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(parser.parse(List.of(new PdfTextLine(1, 10, 10, "Aqualia")))
                .failureReason()).isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
    }

    @Test
    void returnsNotAqualiaWhenMandatoryFieldsAreMissing() {
        assertThat(parser.parse(withoutText(baseLines(), "DOCUMENTO: DOC-1")).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(parser.parse(withoutText(
                baseLines(), "Fecha de emisión: 18/09/2026")).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(parser.parse(withoutText(
                baseLines(), "TITULAR: TITULAR ANONIMO DE PRUEBA")).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(parser.parse(withoutText(
                baseLines(), "FCC Aqualia, S.A. A00000001")).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(parser.parse(withoutText(
                baseLines(), "Excmo. Ayto. de Ejemplo P0000000A")).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThat(parser.parse(withoutText(
                baseLines(), "1")).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
    }

    @Test
    void returnsNotAqualiaWhenInvoiceNumbersAreMissingOrEqual() {
        assertThat(parser.parse(withoutText(
                baseLines(), "Excmo. Ayto. de Ejemplo Factura Nº: BASURA-1")).failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        AqualiaInvoiceParseResult equalNumbers = parser.parse(replaceText(
                baseLines(), "Excmo. Ayto. de Ejemplo Factura Nº: BASURA-1",
                "Excmo. Ayto. de Ejemplo Factura Nº: AGUA-1"));
        assertThat(equalNumbers.isSuccess()).isFalse();
        assertThat(equalNumbers.failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
    }

    @Test
    void returnsInvoiceTotalsMismatchWhenPaymentDoesNotMatchBothInvoices() {
        AqualiaInvoiceParseResult result = parser.parse(replaceText(
                baseLines(), "TOTAL A PAGAR: 68,40 €", "TOTAL A PAGAR: 68,50 €"));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
        assertThatThrownBy(result::document).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void returnsInvoiceTotalsMismatchWhenConceptTaxTotalsAreInconsistent() {
        List<PdfTextLine> lines = withFragment(
                baseLines(), 2, 480, 220, "45,00");

        AqualiaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
    }

    @Test
    void returnsInvoiceTotalsMismatchWhenWaterSectionTotalsAreInconsistent() {
        List<PdfTextLine> lines = withFragment(
                baseLines(), 2, 480, 180, "24,41");

        AqualiaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
    }

    @Test
    void parsesDocumentWithCombinedConceptHeaderInBothSections() {
        AqualiaInvoiceParseResult result =
                parser.parse(withCombinedConceptHeaders(baseLines()));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.failureReason()).isNull();
        InvoiceDocument document = result.document();
        assertThat(document.invoices()).hasSize(2);

        InvoiceDraft waterDraft = document.invoices().get(0);
        Invoice water = waterDraft.invoice();
        assertThat(water.type()).isEqualTo(InvoiceType.WATER);
        assertThat(water.vatAmount()).isEqualByComparingTo("2.54");
        assertThat(water.totalAmount()).isEqualByComparingTo("24.40");
        assertThat(water.paymentTotalAmount()).isEqualByComparingTo("68.40");
        assertThat(waterDraft.lines()).extracting(InvoiceLine::lineType).containsExactly(
                InvoiceLineType.WATER_CONSUMPTION,
                InvoiceLineType.METER_CANON,
                InvoiceLineType.SUPPLY_CONNECTION,
                InvoiceLineType.WATER_SUBTOTAL,
                InvoiceLineType.WATER_VAT,
                InvoiceLineType.WATER_TOTAL,
                InvoiceLineType.TOTAL_TO_PAY);
        InvoiceLine consumption = waterDraft.lines().get(0);
        assertThat(consumption.concept()).isEqualTo("CONSUMO DE AGUA");
        assertThat(consumption.unitPrice()).isEqualByComparingTo("1.2433");
        assertThat(consumption.taxBaseAmount()).isEqualByComparingTo("18.65");
        assertThat(consumption.vatRate()).isEqualByComparingTo("10");
        assertThat(consumption.vatAmount()).isEqualByComparingTo("1.87");
        assertThat(consumption.totalAmount()).isEqualByComparingTo("20.52");
        assertThat(waterDraft.lines().get(1).amount()).isEqualByComparingTo("1.34");
        assertThat(waterDraft.lines().get(1).vatAmount()).isEqualByComparingTo("0.28");
        assertThat(waterDraft.lines().get(2).amount()).isEqualByComparingTo("1.87");
        assertThat(waterDraft.lines().get(2).vatAmount()).isEqualByComparingTo("0.39");
        assertThat(waterDraft.lines().get(3).amount()).isEqualByComparingTo("21.86");
        assertThat(waterDraft.lines().get(4).amount()).isEqualByComparingTo("2.54");
        assertThat(waterDraft.lines().get(5).amount()).isEqualByComparingTo("24.40");
        assertThat(waterDraft.lines().get(6).amount()).isEqualByComparingTo("68.40");

        InvoiceDraft wasteDraft = document.invoices().get(1);
        Invoice waste = wasteDraft.invoice();
        assertThat(waste.type()).isEqualTo(InvoiceType.WASTE);
        assertThat(waste.vatAmount()).isEqualByComparingTo("0");
        assertThat(waste.totalAmount()).isEqualByComparingTo("44.00");
        assertThat(wasteDraft.lines()).extracting(InvoiceLine::lineType).containsExactly(
                InvoiceLineType.WASTE_COLLECTION, InvoiceLineType.WASTE_TOTAL);
        assertThat(wasteDraft.lines().get(0).concept()).isEqualTo("BASURA");
        assertThat(wasteDraft.lines().get(0).amount()).isEqualByComparingTo("44.00");
        assertThat(wasteDraft.lines().get(0).vatRate()).isEqualByComparingTo("0");
        assertThat(wasteDraft.lines().get(0).vatAmount()).isEqualByComparingTo("0");
        assertThat(wasteDraft.lines().get(1).amount()).isEqualByComparingTo("44.00");
    }

    @Test
    void returnsNotAqualiaWhenCombinedConceptHeaderHasNoDeterminableColumns() {
        List<PdfTextLine> lines =
                withoutRightValueColumns(withCombinedConceptHeaders(baseLines()));

        AqualiaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        assertThatThrownBy(result::document).isInstanceOf(IllegalStateException.class);
    }

    private static List<PdfTextLine> withFragment(
            List<PdfTextLine> lines, int page, double x, double y, String text) {
        List<PdfTextLine> result = new ArrayList<>(lines);
        result.removeIf(line -> line.page() == page
                && Math.abs(line.x() - x) < 0.01 && Math.abs(line.y() - y) < 0.01);
        result.add(new PdfTextLine(page, x, y, text));
        return result;
    }

    private static List<PdfTextLine> replaceText(
            List<PdfTextLine> lines, String original, String replacement) {
        return lines.stream()
                .map(line -> original.equals(line.text())
                        ? new PdfTextLine(line.page(), line.x(), line.y(), replacement)
                        : line)
                .toList();
    }

    private static List<PdfTextLine> withoutText(List<PdfTextLine> lines, String text) {
        return lines.stream().filter(line -> !text.equals(line.text())).toList();
    }

    private static List<PdfTextLine> withCombinedConceptHeaders(List<PdfTextLine> lines) {
        List<PdfTextLine> result = new ArrayList<>();
        for (PdfTextLine line : lines) {
            boolean rightHeaderFragment = line.page() == 2
                    && (Math.abs(line.y() - 140) < 0.01 || Math.abs(line.y() - 210) < 0.01)
                    && line.x() >= 360;
            if (!rightHeaderFragment) {
                result.add(line);
            }
        }
        result.add(line(2, 360, 140, "Base Imponible Importe I .V.A. Importe Total"));
        result.add(line(2, 360, 210, "Base Imponible Importe I .V.A. Importe Total"));
        return result;
    }

    private static List<PdfTextLine> withoutRightValueColumns(List<PdfTextLine> lines) {
        return lines.stream()
                .filter(line -> line.page() != 2
                        || (Math.abs(line.x() - 420) >= 0.01
                                && Math.abs(line.x() - 480) >= 0.01))
                .toList();
    }

    private static List<PdfTextLine> baseLines() {
        List<PdfTextLine> lines = new ArrayList<>();
        lines.add(line(1, 50, 100, "FCC Aqualia, S.A. A00000001"));
        lines.add(line(1, 50, 120, "Excmo. Ayto. de Ejemplo P0000000A"));
        lines.add(line(1, 50, 140, "FCC Aqualia, S.A. Factura Nº: AGUA-1"));
        lines.add(line(1, 50, 150, "Excmo. Ayto. de Ejemplo Factura Nº: BASURA-1"));
        lines.add(line(1, 50, 170, "DOCUMENTO: DOC-1"));
        lines.add(line(1, 50, 180, "Fecha de emisión: 18/09/2026"));
        lines.add(line(1, 50, 190, "TITULAR: TITULAR ANONIMO DE PRUEBA"));
        lines.add(line(1, 50, 200, "DIRECCION: CALLE EJEMPLO 135"));
        lines.add(line(1, 50, 210, "POBLACION: Ejemplo 28000 Madrid"));
        lines.add(line(1, 50, 220, "DATOS DEL CONTRATO Nº 99999-1/1 - 000000"));
        lines.add(line(1, 50, 230, "FACTURACIÓN 263 JULIO / SEPTIEMBRE 2026"));
        lines.add(line(1, 50, 240, "NÚMERO CONTADOR: H22VA000001"));
        lines.add(line(1, 50, 250, "CALIBRE: 13"));
        lines.add(line(1, 50, 260, "CAUDAL PERM(M3/H): 2,5"));
        lines.add(line(1, 50, 270, "TIPO DE CONTADOR: INDIVIDUAL NORMAL"));
        lines.add(line(1, 50, 280, "LECTURA ANTERIOR: 10"));
        lines.add(line(1, 200, 280, "FECHA: 18/05/2026"));
        lines.add(line(1, 50, 290, "LECTURA ACTUAL: 20"));
        lines.add(line(1, 200, 290, "FECHA: 13/08/2026"));
        lines.add(line(1, 50, 300, "CONSUMO: 10"));
        lines.add(line(1, 200, 300, "TIPO: REAL"));
        lines.add(line(1, 50, 310, "DÍAS: 87"));
        lines.add(line(1, 50, 320, "TARIFA: DOMESTICA"));
        lines.add(line(1, 50, 330, "CAT.: UNICA"));
        lines.add(line(1, 50, 340, "ACTIVIDAD PPAL.: DOMESTICA USUARIOS: 1"));
        lines.add(line(1, 50, 350, "CONSUMO MEDIO DIARIO: 0 m3"));
        lines.add(line(1, 50, 360, "IMPORTE MEDIO DIARIO: 0,78 €"));
        lines.add(line(1, 50, 370, "TOTAL A PAGAR: 68,40 €"));

        lines.add(line(2, 50, 100, "Blq"));
        lines.add(line(2, 70, 100, "Límite"));
        lines.add(line(2, 95, 100, "m3 Euro/m3 Importe"));
        lines.add(line(2, 50, 110, "1"));
        lines.add(line(2, 75, 110, "15"));
        lines.add(line(2, 100, 110, "15"));
        lines.add(line(2, 130, 110, "1,2433"));
        lines.add(line(2, 170, 110, "18,65"));

        addConceptHeader(lines, 140);
        lines.add(line(2, 50, 150, "CONSUMO DE AGUA"));
        lines.add(line(2, 150, 150, "15"));
        lines.add(line(2, 200, 150, "18,65"));
        lines.add(line(2, 250, 150, "10,00"));
        lines.add(line(2, 300, 150, "10,00%"));
        lines.add(line(2, 360, 150, "18,65"));
        lines.add(line(2, 420, 150, "1,87"));
        lines.add(line(2, 480, 150, "20,52"));
        lines.add(line(2, 50, 160, "CANON DE CONTADOR"));
        lines.add(line(2, 200, 160, "1,34"));
        lines.add(line(2, 250, 160, "21,00"));
        lines.add(line(2, 300, 160, "21,00%"));
        lines.add(line(2, 360, 160, "1,34"));
        lines.add(line(2, 420, 160, "0,28"));
        lines.add(line(2, 480, 160, "1,62"));
        lines.add(line(2, 50, 170, "ACOMETIDA ABASTECIMIENTO"));
        lines.add(line(2, 200, 170, "1,87"));
        lines.add(line(2, 250, 170, "21,00"));
        lines.add(line(2, 300, 170, "21,00%"));
        lines.add(line(2, 360, 170, "1,87"));
        lines.add(line(2, 420, 170, "0,39"));
        lines.add(line(2, 480, 170, "2,26"));
        lines.add(line(2, 50, 180, "TOTAL FACTURA"));
        lines.add(line(2, 360, 180, "21,86"));
        lines.add(line(2, 420, 180, "2,54"));
        lines.add(line(2, 480, 180, "24,40"));

        addConceptHeader(lines, 210);
        lines.add(line(2, 50, 220, "BASURA"));
        lines.add(line(2, 200, 220, "44,00"));
        lines.add(line(2, 250, 220, "Exento"));
        lines.add(line(2, 360, 220, "44,00"));
        lines.add(line(2, 420, 220, "0,00"));
        lines.add(line(2, 480, 220, "44,00"));
        lines.add(line(2, 50, 230, "TOTAL FACTURA"));
        lines.add(line(2, 360, 230, "44,00"));
        lines.add(line(2, 420, 230, "0,00"));
        lines.add(line(2, 480, 230, "44,00"));
        return lines;
    }

    private static void addConceptHeader(List<PdfTextLine> lines, double y) {
        lines.add(line(2, 50, y, "CONCEPTOS FACTURADOS"));
        lines.add(line(2, 150, y, "M3 Fac"));
        lines.add(line(2, 200, y, "Importe"));
        lines.add(line(2, 250, y, "% I .V.A."));
        lines.add(line(2, 300, y, "Tipo I .V.A."));
        lines.add(line(2, 360, y, "Base Imponible"));
        lines.add(line(2, 420, y, "Importe I .V.A."));
        lines.add(line(2, 480, y, "Importe Total"));
    }

    private static PdfTextLine line(int page, double x, double y, String text) {
        return new PdfTextLine(page, x, y, text);
    }
}
