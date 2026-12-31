package com.apphouse.invoices.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.invoices.domain.model.AqualiaInvoiceParseResult;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDraft;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.PdfReadResult;
import com.apphouse.invoices.domain.model.PdfReadStatus;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.model.WaterInvoiceDetail;
import com.apphouse.invoices.domain.service.AqualiaBillParser;
import com.apphouse.invoices.domain.service.IberdrolaBillParser;
import java.time.LocalDate;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

class PdfBoxDocumentReaderTest {

    private static final String PASSWORD = "centinela-secreto-123";

    private final PdfBoxDocumentReader reader = new PdfBoxDocumentReader();

    @Test
    void readsAnonymizedFixtureWithPageAndPositionAndFeedsTheIberdrolaParser() throws Exception {
        byte[] fixture = readFixture();

        PdfReadResult result = reader.read(fixture, null);

        assertThat(result.status()).isEqualTo(PdfReadStatus.READY);
        assertThat(result.isReady()).isTrue();
        assertThat(result.lines()).isNotEmpty();
        assertThat(result.lines()).allSatisfy(line -> {
            assertThat(line.page()).isGreaterThanOrEqualTo(1);
            assertThat(line.x()).isFinite();
            assertThat(line.y()).isFinite();
            assertThat(line.text()).isNotBlank();
        });
        assertThat(result.lines()).extracting(PdfTextLine::page).contains(1, 2);
        String text = result.lines().stream().map(PdfTextLine::text)
                .reduce("", (a, b) -> a + "\n" + b);
        assertThat(text).contains("IBERDROLA CLIENTES, S.A.U.");
        assertThat(text).contains("TITULAR ANONIMO DE PRUEBA");
        assertThat(text).contains("Nº DE CONTRATO: 423025599");
        assertThat(text).contains("DETALLE DE FACTURA");

        IberdrolaInvoiceParseResult parsed = new IberdrolaBillParser().parse(result.lines());
        assertThat(parsed.isSuccess()).isTrue();
        Invoice invoice = parsed.invoice();
        assertThat(invoice.invoiceNumber()).isEqualTo("21261125010038540");
        assertThat(invoice.holderName()).isEqualTo("TITULAR ANONIMO DE PRUEBA");
        assertThat(invoice.supplyAddress()).isEqualTo("CALLE EJEMPLO 135, 28000 MADRID, ESPANA");
        assertThat(invoice.contractedPlan()).isEqualTo("Plan A Tu Medida Contratado");
        assertThat(invoice.contractNumber()).isEqualTo("423025599");
        assertThat(invoice.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(parsed.lines()).hasSize(15);
    }

    @Test
    void readsAnonymizedAqualiaFixtureAndFeedsTheAqualiaParser() throws Exception {
        byte[] fixture = readAqualiaFixture();

        PdfReadResult result = reader.read(fixture, null);

        assertThat(result.status()).isEqualTo(PdfReadStatus.READY);
        assertThat(result.lines()).isNotEmpty();
        assertThat(result.lines()).extracting(PdfTextLine::page).contains(1, 2);
        String text = result.lines().stream().map(PdfTextLine::text)
                .reduce("", (a, b) -> a + "\n" + b);
        assertThat(text).contains("FCC Aqualia, S.A.");
        assertThat(text).contains("TITULAR ANONIMO DE PRUEBA");

        AqualiaInvoiceParseResult parsed = new AqualiaBillParser().parse(result.lines());
        assertThat(parsed.isSuccess()).isTrue();
        assertThat(parsed.document().invoices()).hasSize(2);
        InvoiceDraft waterDraft = parsed.document().invoices().get(0);
        Invoice water = waterDraft.invoice();
        assertThat(water.type()).isEqualTo(InvoiceType.WATER);
        assertThat(water.invoiceNumber()).isEqualTo("00000000U0000001");
        assertThat(water.documentNumber()).isEqualTo("00000000P0000001");
        assertThat(water.issuerName()).isEqualTo("FCC Aqualia, S.A.");
        assertThat(water.issuerTaxId()).isEqualTo("A00000001");
        assertThat(water.holderName()).isEqualTo("TITULAR ANONIMO DE PRUEBA");
        assertThat(water.supplyAddress())
                .isEqualTo("CALLE EJEMPLO 135, Ejemplo 28000 Madrid");
        assertThat(water.contractNumber()).isEqualTo("99999-1/1 - 000000");
        assertThat(water.issueDate()).isEqualTo(LocalDate.of(2026, 9, 18));
        assertThat(water.billedDays()).isEqualTo(87);
        assertThat(water.vatAmount()).isEqualByComparingTo("2.54");
        assertThat(water.totalAmount()).isEqualByComparingTo("24.40");
        assertThat(water.paymentTotalAmount()).isEqualByComparingTo("68.40");
        WaterInvoiceDetail detail = waterDraft.waterDetail();
        assertThat(detail).isNotNull();
        assertThat(detail.billingPeriodLabel())
                .isEqualTo("263 JULIO / SEPTIEMBRE 2026");
        assertThat(detail.meterNumber()).isEqualTo("H22VA000001");
        assertThat(detail.caliber()).isEqualTo("13");
        assertThat(detail.maxFlowM3h()).isEqualByComparingTo("2.5");
        assertThat(detail.meterType()).isEqualTo("INDIVIDUAL NORMAL");
        assertThat(detail.previousReading()).isEqualByComparingTo("0");
        assertThat(detail.previousReadingDate()).isEqualTo(LocalDate.of(2026, 5, 18));
        assertThat(detail.currentReading()).isEqualByComparingTo("0");
        assertThat(detail.currentReadingDate()).isEqualTo(LocalDate.of(2026, 8, 13));
        assertThat(detail.consumptionM3()).isEqualByComparingTo("0");
        assertThat(detail.readingType()).isEqualTo("REAL");
        assertThat(detail.billedDays()).isEqualTo(87);
        assertThat(detail.tariff()).isEqualTo("DOMESTICA");
        assertThat(detail.category()).isEqualTo("UNICA");
        assertThat(detail.mainActivity()).isEqualTo("DOMÉSTICA");
        assertThat(detail.users()).isEqualTo(1);
        assertThat(detail.averageDailyConsumptionM3()).isEqualByComparingTo("0");
        assertThat(detail.averageDailyAmount()).isEqualByComparingTo("0.78");
        assertThat(waterDraft.lines()).extracting(line -> line.lineType()).containsExactly(
                InvoiceLineType.WATER_CONSUMPTION,
                InvoiceLineType.METER_CANON,
                InvoiceLineType.SUPPLY_CONNECTION,
                InvoiceLineType.WATER_SUBTOTAL,
                InvoiceLineType.WATER_VAT,
                InvoiceLineType.WATER_TOTAL,
                InvoiceLineType.TOTAL_TO_PAY);
        assertThat(waterDraft.lines().get(0).limitQuantity()).isEqualByComparingTo("15");
        assertThat(waterDraft.lines().get(0).quantity()).isEqualByComparingTo("15");
        assertThat(waterDraft.lines().get(0).unitPrice()).isEqualByComparingTo("1.2433");
        assertThat(waterDraft.lines().get(0).amount()).isEqualByComparingTo("18.65");
        assertThat(waterDraft.lines().get(6).amount()).isEqualByComparingTo("68.40");

        InvoiceDraft wasteDraft = parsed.document().invoices().get(1);
        Invoice waste = wasteDraft.invoice();
        assertThat(waste.type()).isEqualTo(InvoiceType.WASTE);
        assertThat(waste.invoiceNumber()).isEqualTo("00000000U0000002");
        assertThat(waste.documentNumber()).isEqualTo("00000000P0000001");
        assertThat(waste.issuerName()).isEqualTo("Excmo. Ayto. de Ejemplo");
        assertThat(waste.issuerTaxId()).isEqualTo("P0000000A");
        assertThat(waste.totalAmount()).isEqualByComparingTo("44.00");
        assertThat(waste.vatAmount()).isEqualByComparingTo("0");
        assertThat(waste.paymentTotalAmount()).isEqualByComparingTo("68.40");
        assertThat(wasteDraft.waterDetail()).isNull();
        assertThat(wasteDraft.lines()).extracting(line -> line.lineType()).containsExactly(
                InvoiceLineType.WASTE_COLLECTION, InvoiceLineType.WASTE_TOTAL);
        assertThat(wasteDraft.lines().get(0).vatRate()).isEqualByComparingTo("0");
        assertThat(wasteDraft.lines().get(0).amount()).isEqualByComparingTo("44.00");
    }

    @Test
    void readsPasswordProtectedPdfOnlyWithTheCorrectPassword() throws Exception {
        byte[] encrypted = encryptedPdf(pdfWithText("FACTURA IBERDROLA CIFRADA"), PASSWORD);

        PdfReadResult withoutPassword = reader.read(encrypted, null);
        assertThat(withoutPassword.status()).isEqualTo(PdfReadStatus.PASSWORD_REQUIRED);
        assertThat(withoutPassword.lines()).isEmpty();

        PdfReadResult blankPassword = reader.read(encrypted, "");
        assertThat(blankPassword.status()).isEqualTo(PdfReadStatus.PASSWORD_REQUIRED);

        PdfReadResult wrongPassword = reader.read(encrypted, "otra-contrasena");
        assertThat(wrongPassword.status()).isEqualTo(PdfReadStatus.PASSWORD_INVALID);
        assertThat(wrongPassword.lines()).isEmpty();

        PdfReadResult correctPassword = reader.read(encrypted, PASSWORD);
        assertThat(correctPassword.status()).isEqualTo(PdfReadStatus.READY);
        assertThat(correctPassword.lines()).extracting(PdfTextLine::text)
                .anySatisfy(line -> assertThat(line).contains("FACTURA IBERDROLA CIFRADA"));
    }

    @Test
    void readsNormalPdfWithoutPasswordAndPreservesMultipleLines() throws Exception {
        byte[] pdf = pdfWithText("PRIMERA LINEA", "SEGUNDA LINEA");

        PdfReadResult result = reader.read(pdf, PASSWORD);

        assertThat(result.status()).isEqualTo(PdfReadStatus.READY);
        assertThat(result.lines()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(result.lines()).extracting(PdfTextLine::text)
                .anySatisfy(line -> assertThat(line).contains("PRIMERA LINEA"));
        assertThat(result.lines()).extracting(PdfTextLine::text)
                .anySatisfy(line -> assertThat(line).contains("SEGUNDA LINEA"));
        assertThat(result.lines()).allSatisfy(line -> {
            assertThat(line.page()).isEqualTo(1);
            assertThat(line.x()).isFinite();
            assertThat(line.y()).isFinite();
        });
    }

    @Test
    void returnsTextUnavailableForPdfWithoutExtractableText() throws Exception {
        byte[] blankPdf;
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage(PDRectangle.A4));
            document.save(out);
            blankPdf = out.toByteArray();
        }

        PdfReadResult result = reader.read(blankPdf, null);

        assertThat(result.status()).isEqualTo(PdfReadStatus.TEXT_UNAVAILABLE);
        assertThat(result.lines()).isEmpty();
    }

    @Test
    void returnsTextUnavailableWhenContentExtractionIsForbidden() throws Exception {
        byte[] restricted;
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 750);
                stream.showText("NO SE PUEDE EXTRAER");
                stream.endText();
            }
            AccessPermission permission = new AccessPermission();
            permission.setCanExtractContent(false);
            StandardProtectionPolicy policy =
                    new StandardProtectionPolicy("dueno", PASSWORD, permission);
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            document.save(out);
            restricted = out.toByteArray();
        }

        PdfReadResult result = reader.read(restricted, PASSWORD);

        assertThat(result.status()).isEqualTo(PdfReadStatus.TEXT_UNAVAILABLE);
        assertThat(result.lines()).isEmpty();
    }

    @Test
    void returnsTextUnavailableForInvalidOrMissingContent() {
        assertThat(reader.read(null, null).status()).isEqualTo(PdfReadStatus.TEXT_UNAVAILABLE);
        assertThat(reader.read(new byte[0], null).status())
                .isEqualTo(PdfReadStatus.TEXT_UNAVAILABLE);
        assertThat(reader.read("no es un pdf".getBytes(StandardCharsets.UTF_8), null).status())
                .isEqualTo(PdfReadStatus.TEXT_UNAVAILABLE);
    }

    private static byte[] readFixture() throws IOException {
        try (InputStream stream = PdfBoxDocumentReaderTest.class
                .getResourceAsStream("/invoices/iberdrola-sample-anonymized.pdf")) {
            assertThat(stream).as("fixture PDF anonimizado").isNotNull();
            return stream.readAllBytes();
        }
    }

    private static byte[] readAqualiaFixture() throws IOException {
        try (InputStream stream = PdfBoxDocumentReaderTest.class
                .getResourceAsStream("/invoices/aqualia-sample-anonymized.pdf")) {
            assertThat(stream).as("fixture PDF anonimizado de Aqualia").isNotNull();
            return stream.readAllBytes();
        }
    }

    private static byte[] pdfWithText(String... lines) throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                float y = 750;
                for (String line : lines) {
                    stream.beginText();
                    stream.setFont(font, 12);
                    stream.newLineAtOffset(50, y);
                    stream.showText(line);
                    stream.endText();
                    y -= 20;
                }
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] encryptedPdf(byte[] pdf, String userPassword) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf);
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            StandardProtectionPolicy policy = new StandardProtectionPolicy(
                    "dueno", userPassword, new AccessPermission());
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            document.save(out);
            return out.toByteArray();
        }
    }
}
