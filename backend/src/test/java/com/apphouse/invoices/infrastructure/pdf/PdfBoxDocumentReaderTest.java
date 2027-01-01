package com.apphouse.invoices.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.invoices.domain.model.AqualiaInvoiceParseResult;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDraft;
import com.apphouse.invoices.domain.model.InvoiceLine;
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
    void readsGeneratedVariantPdfWithJoinedLabelsAndVatVariantAndFeedsTheParser()
            throws Exception {
        byte[] pdf = generatedVariantIberdrolaPdf();

        PdfReadResult result = reader.read(pdf, null);

        assertThat(result.status()).isEqualTo(PdfReadStatus.READY);
        IberdrolaInvoiceParseResult parsed = new IberdrolaBillParser().parse(result.lines());
        assertThat(parsed.isSuccess()).isTrue();
        Invoice invoice = parsed.invoice();
        assertThat(invoice.invoiceNumber()).isEqualTo("INV-HIST-042-IT");
        assertThat(invoice.billingPeriodStart()).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(invoice.billingPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(invoice.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(parsed.lines()).anySatisfy(line -> {
            assertThat(line.lineType()).isEqualTo(InvoiceLineType.VAT);
            assertThat(line.concept()).isEqualTo("IVA (*)");
            assertThat(line.amount()).isEqualByComparingTo("11.29");
        });
        assertThat(parsed.lines()).extracting(line -> line.lineType())
                .contains(InvoiceLineType.INVOICE_TOTAL, InvoiceLineType.ENERGY_CONSUMPTION);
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
    void readsAnonymizedAqualiaFixtureWithCombinedConceptHeaderAndFeedsTheParser()
            throws Exception {
        byte[] fixture = readCombinedHeaderAqualiaFixture();

        PdfReadResult result = reader.read(fixture, null);

        assertThat(result.status()).isEqualTo(PdfReadStatus.READY);
        assertThat(result.lines()).extracting(PdfTextLine::text)
                .filteredOn(text -> text.contains("Base Imponible"))
                .containsExactly(
                        "Base Imponible Importe I .V.A. Importe Total",
                        "Base Imponible Importe I .V.A. Importe Total");

        AqualiaInvoiceParseResult parsed = new AqualiaBillParser().parse(result.lines());
        assertThat(parsed.isSuccess()).isTrue();
        assertThat(parsed.document().invoices()).hasSize(2);

        InvoiceDraft waterDraft = parsed.document().invoices().get(0);
        Invoice water = waterDraft.invoice();
        assertThat(water.type()).isEqualTo(InvoiceType.WATER);
        assertThat(water.invoiceNumber()).isEqualTo("00000000U0000001");
        assertThat(water.documentNumber()).isEqualTo("00000000P0000001");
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
        assertThat(waterDraft.lines().get(0).taxBaseAmount()).isEqualByComparingTo("18.65");
        assertThat(waterDraft.lines().get(0).vatAmount()).isEqualByComparingTo("1.87");
        assertThat(waterDraft.lines().get(0).totalAmount()).isEqualByComparingTo("20.52");
        assertThat(waterDraft.lines().get(1).amount()).isEqualByComparingTo("1.34");
        assertThat(waterDraft.lines().get(1).vatAmount()).isEqualByComparingTo("0.28");
        assertThat(waterDraft.lines().get(2).amount()).isEqualByComparingTo("1.87");
        assertThat(waterDraft.lines().get(2).vatAmount()).isEqualByComparingTo("0.39");
        assertThat(waterDraft.lines().get(3).amount()).isEqualByComparingTo("21.86");
        assertThat(waterDraft.lines().get(4).amount()).isEqualByComparingTo("2.54");
        assertThat(waterDraft.lines().get(5).amount()).isEqualByComparingTo("24.40");
        assertThat(waterDraft.lines().get(6).amount()).isEqualByComparingTo("68.40");

        InvoiceDraft wasteDraft = parsed.document().invoices().get(1);
        Invoice waste = wasteDraft.invoice();
        assertThat(waste.type()).isEqualTo(InvoiceType.WASTE);
        assertThat(waste.invoiceNumber()).isEqualTo("00000000U0000002");
        assertThat(waste.vatAmount()).isEqualByComparingTo("0");
        assertThat(waste.totalAmount()).isEqualByComparingTo("44.00");
        assertThat(waste.paymentTotalAmount()).isEqualByComparingTo("68.40");
        assertThat(wasteDraft.lines()).extracting(InvoiceLine::lineType).containsExactly(
                InvoiceLineType.WASTE_COLLECTION, InvoiceLineType.WASTE_TOTAL);
        assertThat(wasteDraft.lines().get(0).amount()).isEqualByComparingTo("44.00");
        assertThat(wasteDraft.lines().get(0).vatRate()).isEqualByComparingTo("0");
        assertThat(wasteDraft.lines().get(1).amount()).isEqualByComparingTo("44.00");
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

    private static byte[] generatedVariantIberdrolaPdf() throws IOException {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDPage page1 = new PDPage(PDRectangle.A4);
            document.addPage(page1);
            try (PDPageContentStream stream = new PDPageContentStream(document, page1)) {
                float height = page1.getMediaBox().getHeight();
                writeAt(stream, font, 60, 50, height, "FACTURA DE");
                writeAt(stream, font, 60, 64, height, "ELECTRICIDAD");
                writeAt(stream, font, 60, 78, height, "IBERDROLA CLIENTES, S.A.U.");
                writeAt(stream, font, 40, 120, height, "Titular");
                writeAt(stream, font, 40, 132, height, "TITULAR ANONIMO DE PRUEBA");
                writeAt(stream, font, 40, 150, height, "Potencia punta: 8 kW");
                writeAt(stream, font, 40, 162, height, "Potencia valle: 8 kW");
                writeAt(stream, font, 40, 180, height, "Direccion de suministro:");
                writeAt(stream, font, 40, 192, height,
                        "CALLE EJEMPLO 135, 28000 MADRID, ESPANA");
                writeAt(stream, font, 40, 210, height, "Plan A Tu Medida Contratado:");
                writeAt(stream, font, 40, 228, height, "No DE CONTRATO: 423025599");
                writeAt(stream, font, 40, 246, height, "RESUMEN DE FACTURA");
                writeAt(stream, font, 40, 264, height,
                        "PERIODO DE FACTURACION: 22/10/2026 - 22/11/2026"
                                + " No FACTURA: INV-HIST-042-IT");
                writeAt(stream, font, 40, 282, height, "DIAS FACTURADOS: 31");
                writeAt(stream, font, 40, 300, height,
                        "FECHA DE EMISION: 25 de noviembre de 2026");
                writeAt(stream, font, 40, 318, height, "FECHA PREVISTA DE COBRO: 03/12/2026");
                writeAt(stream, font, 40, 340, height, "ENERGIA 44,51 €");
                writeAt(stream, font, 40, 352, height, "DESCUENTOS ENERGIA -0,44 €");
                writeAt(stream, font, 40, 364, height, "CARGOS NORMATIVOS 0,77 €");
                writeAt(stream, font, 40, 376, height,
                        "SERVICIOS Y OTROS CONCEPTOS 8,94 €");
                writeAt(stream, font, 40, 388, height, "IVA 11,29 €");
                writeAt(stream, font, 40, 400, height, "TOTAL 65,07 €");
            }
            PDPage page2 = new PDPage(PDRectangle.A4);
            document.addPage(page2);
            try (PDPageContentStream stream = new PDPageContentStream(document, page2)) {
                float height = page2.getMediaBox().getHeight();
                writeAt(stream, font, 50, 60, height, "DETALLE DE FACTURA");
                writeAt(stream, font, 50, 88, height, "IMPORTE TOTAL 53,78 €");
                writeAt(stream, font, 50, 104, height, "IVA (*) 11,29 €");
                writeAt(stream, font, 50, 120, height, "TOTAL IMPORTE FACTURA 65,07 €");
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    private static void writeAt(
            PDPageContentStream stream,
            PDType1Font font,
            float x,
            float topY,
            float height,
            String text) throws IOException {
        stream.beginText();
        stream.setFont(font, 9);
        stream.newLineAtOffset(x, height - topY);
        stream.showText(text);
        stream.endText();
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

    private static byte[] readCombinedHeaderAqualiaFixture() throws IOException {
        try (InputStream stream = PdfBoxDocumentReaderTest.class
                .getResourceAsStream(
                        "/invoices/aqualia-sample-combined-header-anonymized.pdf")) {
            assertThat(stream)
                    .as("fixture PDF anonimizado de Aqualia con cabecera combinada")
                    .isNotNull();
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
