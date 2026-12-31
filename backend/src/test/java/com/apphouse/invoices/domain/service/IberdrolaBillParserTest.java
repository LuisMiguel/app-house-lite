package com.apphouse.invoices.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.invoices.domain.model.IberdrolaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.PdfTextLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class IberdrolaBillParserTest {

    private final IberdrolaBillParser parser = new IberdrolaBillParser();

    @Test
    void parsesIberdrolaInvoiceExtractingHeaderSummaryAndAllFifteenLines() {
        IberdrolaInvoiceParseResult result = parser.parse(sampleLines());

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.failureReason()).isNull();
        Invoice invoice = result.invoice();
        assertThat(invoice.id()).isNull();
        assertThat(invoice.ownerGroupId()).isNull();
        assertThat(invoice.supplier()).isEqualTo(InvoiceSupplier.IBERDROLA);
        assertThat(invoice.type()).isEqualTo(InvoiceType.ELECTRICITY);
        assertThat(invoice.invoiceNumber()).isEqualTo("21261125010038540");
        assertThat(invoice.holderName()).isEqualTo("TITULAR ANONIMO DE PRUEBA");
        assertThat(invoice.supplyAddress())
                .isEqualTo("CALLE EJEMPLO 135, 28000 MADRID, ESPANA");
        assertThat(invoice.contractedPlan()).isEqualTo("Plan A Tu Medida Contratado");
        assertThat(invoice.contractNumber()).isEqualTo("423025599");
        assertThat(invoice.peakPowerKw()).isEqualByComparingTo("8");
        assertThat(invoice.valleyPowerKw()).isEqualByComparingTo("8");
        assertThat(invoice.billingPeriodStart()).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(invoice.billingPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(invoice.billedDays()).isEqualTo(31);
        assertThat(invoice.issueDate()).isEqualTo(LocalDate.of(2026, 11, 25));
        assertThat(invoice.expectedPaymentDate()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(invoice.energyAmount()).isEqualByComparingTo("44.51");
        assertThat(invoice.energyDiscountAmount()).isEqualByComparingTo("-0.44");
        assertThat(invoice.regulatedChargesAmount()).isEqualByComparingTo("0.77");
        assertThat(invoice.servicesOtherAmount()).isEqualByComparingTo("8.94");
        assertThat(invoice.vatAmount()).isEqualByComparingTo("11.29");
        assertThat(invoice.totalAmount()).isEqualByComparingTo("65.07");
        assertThat(invoice.currency()).isEqualTo("EUR");
        assertThat(invoice.sourceMessageId()).isNull();
        assertThat(invoice.createdAt()).isNull();

        List<InvoiceLine> lines = result.lines();
        assertThat(lines).hasSize(15);
        assertThat(lines).extracting(InvoiceLine::lineType).containsExactly(
                InvoiceLineType.POWER_PEAK,
                InvoiceLineType.POWER_VALLEY,
                InvoiceLineType.POWER_TOTAL,
                InvoiceLineType.ENERGY_CONSUMPTION,
                InvoiceLineType.ENERGY_DISCOUNT,
                InvoiceLineType.REGULATED_BONO_SOCIAL,
                InvoiceLineType.ELECTRICITY_TAX,
                InvoiceLineType.ENERGY_TOTAL,
                InvoiceLineType.SERVICE_METER_RENTAL,
                InvoiceLineType.SERVICE_EMERGENCY_ELECTRIC,
                InvoiceLineType.SERVICE_SMART_HOME,
                InvoiceLineType.SERVICES_TOTAL,
                InvoiceLineType.SUBTOTAL,
                InvoiceLineType.VAT,
                InvoiceLineType.INVOICE_TOTAL);
        assertThat(lines).extracting(InvoiceLine::sortOrder)
                .containsExactlyElementsOf(List.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14));

        InvoiceLine peak = lines.get(0);
        assertThat(peak.concept()).isEqualTo("Potencia facturada Punta");
        assertThat(peak.quantity()).isEqualByComparingTo("8");
        assertThat(peak.unit()).isEqualTo("kW");
        assertThat(peak.unitPrice()).isEqualByComparingTo("0.108192");
        assertThat(peak.amount()).isEqualByComparingTo("26.83");
        assertThat(peak.periodEndDate()).isEqualTo(LocalDate.of(2026, 11, 22));

        InvoiceLine valley = lines.get(1);
        assertThat(valley.concept()).isEqualTo("Potencia facturada Valle");
        assertThat(valley.quantity()).isEqualByComparingTo("8");
        assertThat(valley.unit()).isEqualTo("kW");
        assertThat(valley.unitPrice()).isEqualByComparingTo("0.050658");
        assertThat(valley.amount()).isEqualByComparingTo("12.56");

        InvoiceLine powerTotal = lines.get(2);
        assertThat(powerTotal.concept()).isEqualTo("Total importe potencia hasta 22/11/2026");
        assertThat(powerTotal.amount()).isEqualByComparingTo("39.39");
        assertThat(powerTotal.periodEndDate()).isEqualTo(LocalDate.of(2026, 11, 22));

        InvoiceLine consumption = lines.get(3);
        assertThat(consumption.concept()).isEqualTo("Energía consumida");
        assertThat(consumption.quantity()).isEqualByComparingTo("18");
        assertThat(consumption.unit()).isEqualTo("kWh");
        assertThat(consumption.unitPrice()).isEqualByComparingTo("0.163604");
        assertThat(consumption.amount()).isEqualByComparingTo("2.94");

        InvoiceLine discount = lines.get(4);
        assertThat(discount.concept()).isEqualTo("Descuento sobre consumo 15%");
        assertThat(discount.discountPercent()).isEqualByComparingTo("15");
        assertThat(discount.amount()).isEqualByComparingTo("-0.44");

        InvoiceLine bonoSocial = lines.get(5);
        assertThat(bonoSocial.concept()).isEqualTo("Financiación bono social fijo");
        assertThat(bonoSocial.quantity()).isEqualByComparingTo("31");
        assertThat(bonoSocial.unit()).isEqualTo("días");
        assertThat(bonoSocial.unitPrice()).isEqualByComparingTo("0.024688");
        assertThat(bonoSocial.amount()).isEqualByComparingTo("0.77");

        InvoiceLine tax = lines.get(6);
        assertThat(tax.concept()).isEqualTo("Impuesto sobre electricidad");
        assertThat(tax.unit()).isEqualTo("%");
        assertThat(tax.amount()).isEqualByComparingTo("2.18");

        assertThat(lines.get(7).concept()).isEqualTo("TOTAL ENERGÍA");
        assertThat(lines.get(7).amount()).isEqualByComparingTo("44.84");

        InvoiceLine meter = lines.get(8);
        assertThat(meter.concept()).isEqualTo("Alquiler equipos medida");
        assertThat(meter.quantity()).isEqualByComparingTo("31");
        assertThat(meter.unit()).isEqualTo("días");
        assertThat(meter.unitPrice()).isEqualByComparingTo("0.044712");
        assertThat(meter.amount()).isEqualByComparingTo("1.39");

        InvoiceLine emergency = lines.get(9);
        assertThat(emergency.concept()).isEqualTo("Servicio Urgencias Eléctricas");
        assertThat(emergency.quantity()).isEqualByComparingTo("1.02");
        assertThat(emergency.unit()).isEqualTo("meses");
        assertThat(emergency.unitPrice()).isEqualByComparingTo("3.95");
        assertThat(emergency.amount()).isEqualByComparingTo("4.03");

        InvoiceLine smartHome = lines.get(10);
        assertThat(smartHome.concept()).isEqualTo("Asistente Smart Hogar");
        assertThat(smartHome.quantity()).isEqualByComparingTo("1.02");
        assertThat(smartHome.unit()).isEqualTo("meses");
        assertThat(smartHome.unitPrice()).isEqualByComparingTo("3.45");
        assertThat(smartHome.amount()).isEqualByComparingTo("3.52");

        assertThat(lines.get(11).concept())
                .isEqualTo("TOTAL SERVICIOS Y OTROS CONCEPTOS");
        assertThat(lines.get(11).amount()).isEqualByComparingTo("8.94");
        assertThat(lines.get(12).concept()).isEqualTo("IMPORTE TOTAL");
        assertThat(lines.get(12).amount()).isEqualByComparingTo("53.78");
        assertThat(lines.get(13).concept()).isEqualTo("IVA");
        assertThat(lines.get(13).unit()).isEqualTo("%");
        assertThat(lines.get(13).amount()).isEqualByComparingTo("11.29");
        assertThat(lines.get(14).concept()).isEqualTo("TOTAL IMPORTE FACTURA");
        assertThat(lines.get(14).amount()).isEqualByComparingTo("65.07");
    }

    @Test
    void toleratesLabelVariantsDotLeadersAndSpanishThousandSeparators() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.replaceAll(line -> {
            String text = line.text();
            if (text.equals("Nº DE CONTRATO: 423025599")) {
                text = "N° de contrato: 4.230.255.99";
            } else if (text.equals("Nº FACTURA:")) {
                text = "N.º FACTURA:";
            } else if (text.equals("PERIODO DE FACTURACIÓN:")) {
                text = "Periodo de facturacion:";
            } else if (text.equals("FECHA DE EMISIÓN:")) {
                text = "Fecha de emision:";
            } else if (text.equals("Plan A Tu Medida Contratado:")) {
                text = "PLAN A TU MEDIDA CONTRATADO:";
            } else if (text.equals("CARGOS NORMATIVOS")) {
                text = "CARGOS  NORMATIVOS";
            } else if (text.equals("44,51 €")) {
                text = "44,51 €";
            } else if (text.equals("TOTAL")) {
                text = "Total";
            } else if (text.equals("65,07 €") && line.y() < 500) {
                text = "65,07 EUR";
            }
            return new PdfTextLine(line.page(), line.x(), line.y(), text);
        });

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.invoice().contractNumber()).isEqualTo("4.230.255.99");
        assertThat(result.invoice().invoiceNumber()).isEqualTo("21261125010038540");
        assertThat(result.invoice().contractedPlan()).isEqualTo("PLAN A TU MEDIDA CONTRATADO");
        assertThat(result.invoice().totalAmount()).isEqualByComparingTo("65.07");
    }

    @Test
    void parsesSpanishThousandsInAmounts() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.replaceAll(line -> switch (line.text()) {
            case "44,51 €" -> line.page() == 1
                    ? new PdfTextLine(line.page(), line.x(), line.y(), "1.044,51 €") : line;
            case "65,07 €" -> new PdfTextLine(line.page(), line.x(), line.y(), "1.065,07 €");
            case "53,78 €" -> new PdfTextLine(line.page(), line.x(), line.y(), "1.053,78 €");
            case "11,29 €" -> new PdfTextLine(line.page(), line.x(), line.y(), "11,29 €");
            default -> line;
        });

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.invoice().energyAmount()).isEqualByComparingTo("1044.51");
        assertThat(result.invoice().totalAmount()).isEqualByComparingTo("1065.07");
    }

    @Test
    void returnsNotIberdrolaWhenDocumentDoesNotMentionIberdrola() {
        IberdrolaInvoiceParseResult result = parser.parse(List.of(
                new PdfTextLine(1, 40, 40, "FACTURA DE OTRO PROVEEDOR"),
                new PdfTextLine(1, 40, 60, "TOTAL 10,00 €")));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        assertThat(result.toString()).contains("success=false");
    }

    @Test
    void rejectsEmptyOrBlankLinesAsTextUnavailable() {
        assertThat(parser.parse(null).failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        assertThat(parser.parse(List.of()).failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        assertThat(parser.parse(List.of(new PdfTextLine(1, 10, 10, "   "))).failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
    }

    @Test
    void returnsTotalsMismatchWhenSubtotalPlusVatDiffersFromInvoiceTotal() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.replaceAll(line -> line.text().equals("65,07 €") && line.page() == 2
                ? new PdfTextLine(line.page(), line.x(), line.y(), "65,08 €") : line);

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
    }

    @Test
    void returnsTotalsMismatchWhenHeaderTotalDiffersFromInvoiceTotal() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.replaceAll(line -> line.text().equals("65,07 €") && line.page() == 1
                ? new PdfTextLine(line.page(), line.x(), line.y(), "65,08 €") : line);

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
    }

    @Test
    void returnsNotIberdrolaWhenRequiredHeaderFieldsAreMissing() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.text().equals("Nº FACTURA:")
                || line.text().equals("21261125010038540"));

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
    }

    @Test
    void returnsNotIberdrolaWhenDetailTotalsAreMissing() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.text().equals("TOTAL IMPORTE FACTURA"));

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
    }

    @Test
    void regressionParsesJoinedLabelsHardSpaceAndVatVariant() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.page() == 1 && Math.abs(line.y() - 375.0) < 0.5);
        lines.removeIf(line -> line.page() == 1 && Math.abs(line.y() - 384.0) < 0.5);
        lines.add(l(1, 40, 375,
                "PERIODO DE FACTURACIÓN: 22/10/2026 - 22/11/2026 Nº FACTURA: 21261125010038540"));
        lines.replaceAll(line -> {
            if (line.text().equals("65,07 €")) {
                return new PdfTextLine(line.page(), line.x(), line.y(), "65,07\u00A0€");
            }
            if (line.page() == 2 && line.text().equals("IVA")) {
                return new PdfTextLine(line.page(), line.x(), line.y(), "IVA (*)");
            }
            return line;
        });

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.invoice().invoiceNumber()).isEqualTo("21261125010038540");
        assertThat(result.invoice().billingPeriodStart()).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(result.invoice().billingPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(result.invoice().totalAmount()).isEqualByComparingTo("65.07");
        assertThat(result.lines()).hasSize(15);
    }

    @Test
    void parsesJoinedPeriodAndInvoiceLabelsWithValuesInNextRow() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.page() == 1 && Math.abs(line.y() - 375.0) < 0.5);
        lines.add(l(1, 40, 375, "PERIODO DE FACTURACIÓN: Nº FACTURA:"));

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.invoice().invoiceNumber()).isEqualTo("21261125010038540");
        assertThat(result.invoice().billingPeriodStart()).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(result.invoice().billingPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
    }

    @Test
    void parsesAmountsWithNonBreakingSpaceBeforeEuro() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.replaceAll(line -> {
            if (line.text().equals("65,07 €")) {
                return new PdfTextLine(line.page(), line.x(), line.y(), "65,07\u00A0€");
            }
            if (line.text().equals("44,51 €")) {
                return new PdfTextLine(line.page(), line.x(), line.y(), "44,51\u00A0€");
            }
            return line;
        });

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.invoice().totalAmount()).isEqualByComparingTo("65.07");
        assertThat(result.invoice().energyAmount()).isEqualByComparingTo("44.51");
    }

    @Test
    void recognizesIvaAsteriskVariant() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        replaceText(lines, "IVA", "IVA (*)");

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        InvoiceLine vat = result.lines().stream()
                .filter(line -> line.lineType() == InvoiceLineType.VAT)
                .findFirst().orElseThrow();
        assertThat(vat.concept()).isEqualTo("IVA (*)");
        assertThat(vat.amount()).isEqualByComparingTo("11.29");
    }

    @Test
    void recognizesIvaReducidoVariant() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        replaceText(lines, "IVA", "IVA REDUCIDO (*)");
        lines.replaceAll(line -> line.page() == 1 && line.text().startsWith("IVA")
                ? new PdfTextLine(line.page(), line.x(), line.y(),
                        "IVA REDUCIDO (*).......................................................................11,29 €")
                : line);

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.invoice().vatAmount()).isEqualByComparingTo("11.29");
        InvoiceLine vat = result.lines().stream()
                .filter(line -> line.lineType() == InvoiceLineType.VAT)
                .findFirst().orElseThrow();
        assertThat(vat.concept()).isEqualTo("IVA REDUCIDO (*)");
        assertThat(vat.amount()).isEqualByComparingTo("11.29");
    }

    @Test
    void sumsAllVatDetailLinesForTotalsValidation() {
        List<PdfTextLine> lines = withTwoDetailVatLines(
                "IVA (*)", "6,00 €", "IVA REDUCIDO (*)", "5,29 €");

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        List<InvoiceLine> vatLines = result.lines().stream()
                .filter(line -> line.lineType() == InvoiceLineType.VAT)
                .toList();
        assertThat(vatLines).hasSize(2);
        assertThat(vatLines.stream().map(InvoiceLine::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("11.29");
    }

    @Test
    void returnsTotalsMismatchWhenSumOfVatLinesDoesNotReconcile() {
        List<PdfTextLine> lines = withTwoDetailVatLines(
                "IVA (*)", "6,00 €", "IVA REDUCIDO (*)", "5,00 €");

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
    }

    @Test
    void keepsRepeatedDetailLinesWhenBillingPeriodIsSplit() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.add(l(2, 49, 255, "Potencia facturada"));
        lines.add(l(2, 270, 255, "Punta 4 kW x 15 días x 0,108192 €/kW día"));
        lines.add(l(2, 539, 255, "12,98 €"));
        lines.add(l(2, 49, 340, "Financiación bono social fijo"));
        lines.add(l(2, 270, 340, "15 días x 0,024688 €/día"));
        lines.add(l(2, 543, 340, "0,37 €"));

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        List<InvoiceLine> detail = result.lines();
        assertThat(detail).hasSize(17);
        assertThat(detail.stream()
                .filter(line -> line.lineType() == InvoiceLineType.POWER_PEAK)
                .count()).isEqualTo(2);
        assertThat(detail.stream()
                .filter(line -> line.lineType() == InvoiceLineType.REGULATED_BONO_SOCIAL)
                .count()).isEqualTo(2);
        assertThat(detail.stream()
                .filter(line -> line.lineType() == InvoiceLineType.POWER_PEAK)
                .map(InvoiceLine::amount))
                .anySatisfy(amount -> assertThat(amount).isEqualByComparingTo("12.98"));
        assertThat(detail.get(detail.size() - 1).sortOrder()).isEqualTo(detail.size() - 1);
    }

    @Test
    void defaultsMissingEnergyConsumptionToZero() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        removeRows(lines, 2, 283);

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.lines()).hasSize(15);
        InvoiceLine consumption = result.lines().stream()
                .filter(line -> line.lineType() == InvoiceLineType.ENERGY_CONSUMPTION)
                .findFirst().orElseThrow();
        assertThat(consumption.amount()).isEqualByComparingTo("0");
        assertThat(consumption.quantity()).isNull();
    }

    @Test
    void toleratesAbsentOptionalEnergyTaxAndServiceLines() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        removeRows(lines, 2, 283, 295, 351, 363, 377, 388, 399, 411, 422);

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isTrue();
        List<InvoiceLineType> types = result.lines().stream()
                .map(InvoiceLine::lineType)
                .toList();
        assertThat(types).doesNotContain(
                InvoiceLineType.ENERGY_DISCOUNT,
                InvoiceLineType.ELECTRICITY_TAX,
                InvoiceLineType.ENERGY_TOTAL,
                InvoiceLineType.SERVICE_METER_RENTAL,
                InvoiceLineType.SERVICE_EMERGENCY_ELECTRIC,
                InvoiceLineType.SERVICE_SMART_HOME,
                InvoiceLineType.SERVICES_TOTAL);
        assertThat(types).contains(
                InvoiceLineType.SUBTOTAL,
                InvoiceLineType.VAT,
                InvoiceLineType.INVOICE_TOTAL,
                InvoiceLineType.ENERGY_CONSUMPTION);
        assertThat(result.lines().stream()
                .filter(line -> line.lineType() == InvoiceLineType.ENERGY_CONSUMPTION)
                .findFirst().orElseThrow().amount()).isEqualByComparingTo("0");
    }

    @Test
    void rejectsInvoiceWhenPeriodStartIsMissing() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        replaceText(lines, "22/10/2026 - 22/11/2026", "- 22/11/2026");

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        assertThat(result.toString()).doesNotContain("21261125010038540");
    }

    @Test
    void rejectsInvoiceWhenPeriodEndIsMissing() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        replaceText(lines, "22/10/2026 - 22/11/2026", "22/10/2026");

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
    }

    @Test
    void rejectsInvoiceWhenPeriodLabelIsMissing() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.page() == 1
                && line.text().equals("PERIODO DE FACTURACIÓN:"));

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
    }

    @Test
    void rejectsInvoiceWhenHeaderTotalIsMissing() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.page() == 1
                && (line.text().equals("TOTAL") || line.text().equals("65,07 €")));

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
    }

    @Test
    void rejectsInvoiceWhenInvoiceTotalLineHasNoAmount() {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.page() == 2 && Math.abs(line.y() - 459.0) < 0.5
                && line.text().equals("65,07 €"));

        IberdrolaInvoiceParseResult result = parser.parse(lines);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.failureReason())
                .isEqualTo(IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
    }

    private static List<PdfTextLine> withTwoDetailVatLines(
            String firstLabel, String firstAmount, String secondLabel, String secondAmount) {
        List<PdfTextLine> lines = new ArrayList<>(sampleLines());
        lines.removeIf(line -> line.page() == 2 && Math.abs(line.y() - 448.0) < 0.5);
        lines.add(l(2, 49, 448, firstLabel));
        lines.add(l(2, 270, 448, "21 % s/26,39 €"));
        lines.add(l(2, 541, 448, firstAmount));
        lines.add(l(2, 49, 453, secondLabel));
        lines.add(l(2, 270, 453, "5 % s/..."));
        lines.add(l(2, 541, 453, secondAmount));
        return lines;
    }

    private static void replaceText(List<PdfTextLine> lines, String from, String to) {
        lines.replaceAll(line -> line.text().equals(from)
                ? new PdfTextLine(line.page(), line.x(), line.y(), to)
                : line);
    }

    private static void removeRows(List<PdfTextLine> lines, int page, double... ys) {
        lines.removeIf(line -> {
            if (line.page() != page) {
                return false;
            }
            for (double y : ys) {
                if (Math.abs(line.y() - y) < 0.5) {
                    return true;
                }
            }
            return false;
        });
    }

    private static List<PdfTextLine> sampleLines() {
        List<PdfTextLine> lines = new ArrayList<>();
        int p = 1;
        lines.add(l(p, 103, 51, "FACTURA DE"));
        lines.add(l(p, 103, 68, "ELECTRICIDAD"));
        lines.add(l(p, 103, 84, "IBERDROLA CLIENTES, S.A.U."));
        lines.add(l(p, 40, 191, "Titular"));
        lines.add(l(p, 40, 203, "TITULAR ANONIMO DE PRUEBA"));
        lines.add(l(p, 153, 191, "Potencia:"));
        lines.add(l(p, 153, 203, "Potencia punta: 8 kW"));
        lines.add(l(p, 153, 211, "Potencia valle: 8 kW"));
        lines.add(l(p, 40, 223, "Dirección de suministro:"));
        lines.add(l(p, 153, 223, "Plan A Tu Medida Contratado:"));
        lines.add(l(p, 153, 235, "PLAN ESTABLE"));
        lines.add(l(p, 40, 235, "CALLE EJEMPLO 135"));
        lines.add(l(p, 40, 244, "28000 MADRID"));
        lines.add(l(p, 40, 253, "ESPANA"));
        lines.add(l(p, 70, 287, "Nº DE CONTRATO: 423025599"));
        lines.add(l(p, 51, 342, "RESUMEN DE FACTURA"));
        lines.add(l(p, 40, 375, "PERIODO DE FACTURACIÓN:"));
        lines.add(l(p, 165, 375, "Nº FACTURA:"));
        lines.add(l(p, 40, 384, "22/10/2026 - 22/11/2026"));
        lines.add(l(p, 165, 384, "21261125010038540"));
        lines.add(l(p, 40, 403, "DIAS FACTURADOS:"));
        lines.add(l(p, 165, 403, "FECHA DE EMISIÓN:"));
        lines.add(l(p, 40, 412, "31"));
        lines.add(l(p, 165, 412, "25 de noviembre de 2026"));
        lines.add(l(p, 41, 442, "ENERGÍA............................................................................."));
        lines.add(l(p, 244, 442, "44,51 €"));
        lines.add(l(p, 41, 462, "DESCUENTOS ENERGÍA"));
        lines.add(l(p, 146, 462, "..............................................-0,44 €"));
        lines.add(l(p, 41, 482, "CARGOS NORMATIVOS"));
        lines.add(l(p, 144, 482, "................................................."));
        lines.add(l(p, 248, 482, "0,77 €"));
        lines.add(l(p, 41, 502, "SERVICIOS Y OTROS CONCEPTOS...........................8,94 €"));
        lines.add(l(p, 41, 522, "IVA...........................................................................................11,29 €"));
        lines.add(l(p, 40, 549, "TOTAL"));
        lines.add(l(p, 205, 552, "65,07 €"));
        lines.add(l(p, 40, 582, "FECHA PREVISTA DE COBRO: 03/12/2026"));

        p = 2;
        lines.add(l(p, 66, 216, "DETALLE DE FACTURA"));
        lines.add(l(p, 49, 238, "ENERGÍA"));
        lines.add(l(p, 49, 249, "Potencia facturada"));
        lines.add(l(p, 270, 249, "Punta 8 kW x 31 días x 0,108192 €/kW día"));
        lines.add(l(p, 539, 249, "26,83 €"));
        lines.add(l(p, 270, 261, "Valle 8 kW x 31 días x 0,050658 €/kW día"));
        lines.add(l(p, 541, 261, "12,56 €"));
        lines.add(l(p, 49, 272, "Total importe potencia hasta 22/11/2026"));
        lines.add(l(p, 491, 272, "39,39 €"));
        lines.add(l(p, 49, 283, "Energía consumida"));
        lines.add(l(p, 270, 283, "18 kWh x 0,163604 €/kWh"));
        lines.add(l(p, 543, 283, "2,94 €"));
        lines.add(l(p, 49, 295, "Descuento sobre consumo 15%"));
        lines.add(l(p, 270, 295, "15 % s/2,94 €"));
        lines.add(l(p, 540, 295, "-0,44 €"));
        lines.add(l(p, 49, 317, "CARGOS NORMATIVOS"));
        lines.add(l(p, 49, 329, "Financiación bono social fijo"));
        lines.add(l(p, 270, 329, "31 días x 0,024688 €/día"));
        lines.add(l(p, 543, 329, "0,77 €"));
        lines.add(l(p, 49, 351, "Impuesto sobre electricidad"));
        lines.add(l(p, 270, 351, "5,11269632 % s/42,66 €"));
        lines.add(l(p, 545, 351, "2,18 €"));
        lines.add(l(p, 49, 363, "TOTAL ENERGÍA"));
        lines.add(l(p, 537, 363, "44,84 €"));
        lines.add(l(p, 49, 377, "SERVICIOS Y OTROS CONCEPTOS"));
        lines.add(l(p, 49, 388, "Alquiler equipos medida"));
        lines.add(l(p, 270, 388, "31 días x 0,044712 €/día"));
        lines.add(l(p, 545, 388, "1,39 €"));
        lines.add(l(p, 49, 399, "Servicio Urgencias Eléctricas"));
        lines.add(l(p, 270, 399, "1,02 meses x 3,95 €/mes"));
        lines.add(l(p, 542, 399, "4,03 €"));
        lines.add(l(p, 49, 411, "Asistente Smart Hogar"));
        lines.add(l(p, 270, 411, "1,02 meses x 3,45 €/mes"));
        lines.add(l(p, 543, 411, "3,52 €"));
        lines.add(l(p, 49, 422, "TOTAL SERVICIOS Y OTROS CONCEPTOS"));
        lines.add(l(p, 541, 422, "8,94 €"));
        lines.add(l(p, 49, 436, "IMPORTE TOTAL"));
        lines.add(l(p, 538, 436, "53,78 €"));
        lines.add(l(p, 49, 448, "IVA"));
        lines.add(l(p, 270, 448, "21 % s/53,78 €"));
        lines.add(l(p, 541, 448, "11,29 €"));
        lines.add(l(p, 49, 459, "TOTAL IMPORTE FACTURA"));
        lines.add(l(p, 537, 459, "65,07 €"));
        lines.add(l(p, 66, 499, "INFORMACION ADICIONAL"));
        return lines;
    }

    private static PdfTextLine l(int page, double x, double y, String text) {
        return new PdfTextLine(page, x, y, text);
    }
}
