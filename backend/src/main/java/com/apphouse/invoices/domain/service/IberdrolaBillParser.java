package com.apphouse.invoices.domain.service;

import com.apphouse.invoices.domain.model.IberdrolaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.PdfTextLine;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.Fragment;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.MoneyMatch;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.Row;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Parser de facturas eléctricas de Iberdrola a partir de líneas de texto con posición. Java puro,
 * sin PDFBox ni Spring. Normaliza etiquetas (acentos, mayúsculas, espacios, {@code Nº/N°} y puntos
 * de relleno), interpreta números y fechas españolas y valida la coherencia de totales.
 */
public class IberdrolaBillParser {

    public IberdrolaInvoiceParseResult parse(List<PdfTextLine> lines) {
        List<Fragment> fragments = InvoicePdfTextSupport.toFragments(lines);
        if (fragments.isEmpty()) {
            return IberdrolaInvoiceParseResult.failure(
                    IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        }
        if (fragments.stream().noneMatch(f -> f.plain().contains("iberdrola"))) {
            return IberdrolaInvoiceParseResult.failure(
                    IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        }
        try {
            List<Row> rows = InvoicePdfTextSupport.toRows(fragments);

            String holderName = InvoicePdfTextSupport.extractBlockBelow(
                    fragments, "titular", true, IberdrolaBillParser::isKnownLabel);
            String supplyAddress = InvoicePdfTextSupport.extractBlockBelow(
                    fragments, "direccion de suministro", false,
                    IberdrolaBillParser::isKnownLabel);
            String contractedPlan = extractContractedPlan(fragments);
            String contractNumber =
                    InvoicePdfTextSupport.extractValueAfterLabel(fragments, "no de contrato");
            BigDecimal peakPowerKw = parseQuantity(InvoicePdfTextSupport.extractValueAfterLabel(
                    fragments, "potencia punta"));
            BigDecimal valleyPowerKw = parseQuantity(InvoicePdfTextSupport.extractValueAfterLabel(
                    fragments, "potencia valle"));

            String periodRaw = InvoicePdfTextSupport.extractValueAfterLabel(
                    fragments, "periodo de facturacion");
            List<LocalDate> periodDates = InvoicePdfTextSupport.extractDates(periodRaw);
            LocalDate billingPeriodStart = periodDates.size() > 0 ? periodDates.get(0) : null;
            LocalDate billingPeriodEnd = periodDates.size() > 1 ? periodDates.get(1) : null;

            String invoiceNumber = InvoicePdfTextSupport.extractValueAfterLabel(
                    fragments, "no factura");
            Integer billedDays = InvoicePdfTextSupport.parseInteger(
                    InvoicePdfTextSupport.extractValueAfterLabel(fragments, "dias facturados"));
            LocalDate issueDate = InvoicePdfTextSupport.parseDate(
                    InvoicePdfTextSupport.extractValueAfterLabel(fragments, "fecha de emision"));
            LocalDate expectedPaymentDate = InvoicePdfTextSupport.parseDate(
                    InvoicePdfTextSupport.extractValueAfterLabel(
                            fragments, "fecha prevista de cobro"));

            BigDecimal energyAmount = summaryAmount(rows, "energia");
            BigDecimal energyDiscountAmount = summaryAmount(rows, "descuentos energia");
            BigDecimal regulatedChargesAmount = summaryAmount(rows, "cargos normativos");
            BigDecimal servicesOtherAmount = summaryAmount(rows, "servicios y otros conceptos");
            BigDecimal vatAmount = summaryAmount(rows, "iva");
            BigDecimal totalAmount = summaryAmount(rows, "total");

            if (invoiceNumber == null || invoiceNumber.isBlank() || issueDate == null
                    || totalAmount == null) {
                return IberdrolaInvoiceParseResult.failure(
                        IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
            }

            List<InvoiceLine> invoiceLines = parseDetail(rows, billingPeriodEnd);
            Optional<BigDecimal> subtotal = amountOf(invoiceLines, InvoiceLineType.SUBTOTAL);
            Optional<BigDecimal> detailVat = amountOf(invoiceLines, InvoiceLineType.VAT);
            Optional<BigDecimal> detailTotal = amountOf(
                    invoiceLines, InvoiceLineType.INVOICE_TOTAL);
            if (subtotal.isEmpty() || detailVat.isEmpty() || detailTotal.isEmpty()) {
                return IberdrolaInvoiceParseResult.failure(
                        IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
            }
            if (subtotal.get().add(detailVat.get()).compareTo(detailTotal.get()) != 0) {
                return IberdrolaInvoiceParseResult.failure(
                        IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
            }
            if (totalAmount.compareTo(detailTotal.get()) != 0) {
                return IberdrolaInvoiceParseResult.failure(
                        IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
            }

            Invoice invoice = new Invoice(
                    null,
                    null,
                    InvoiceSupplier.IBERDROLA,
                    InvoiceType.ELECTRICITY,
                    invoiceNumber.trim(),
                    null,
                    null,
                    null,
                    holderName,
                    supplyAddress,
                    contractedPlan,
                    contractNumber,
                    peakPowerKw,
                    valleyPowerKw,
                    billingPeriodStart,
                    billingPeriodEnd,
                    billedDays,
                    issueDate,
                    expectedPaymentDate,
                    energyAmount,
                    energyDiscountAmount,
                    regulatedChargesAmount,
                    servicesOtherAmount,
                    vatAmount,
                    totalAmount,
                    null,
                    "EUR",
                    null,
                    null,
                    null,
                    null);
            return IberdrolaInvoiceParseResult.success(invoice, invoiceLines);
        } catch (RuntimeException ex) {
            return IberdrolaInvoiceParseResult.failure(
                    IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        }
    }

    private static String extractContractedPlan(List<Fragment> fragments) {
        for (Fragment fragment : fragments) {
            if (fragment.plain().startsWith("plan")
                    && fragment.plain().contains("contratado")) {
                String original = fragment.original().trim();
                if (original.endsWith(":")) {
                    original = original.substring(0, original.length() - 1).trim();
                }
                return original.isBlank() ? null : original;
            }
        }
        return InvoicePdfTextSupport.extractValueAfterLabel(fragments, "plan contratado");
    }

    private static boolean isKnownLabel(String plain) {
        return plain.startsWith("direccion de suministro")
                || plain.equals("titular")
                || plain.startsWith("potencia")
                || plain.startsWith("plan ")
                || plain.startsWith("no de contrato")
                || plain.startsWith("periodo de facturacion")
                || plain.startsWith("no factura")
                || plain.startsWith("dias facturados")
                || plain.startsWith("fecha de emision")
                || plain.startsWith("fecha prevista de cobro")
                || plain.startsWith("resumen de factura")
                || plain.startsWith("detalle de factura");
    }

    private static BigDecimal summaryAmount(List<Row> rows, String label) {
        String expectedCanonical = InvoicePdfTextSupport.canonical(label);
        for (Row row : rows) {
            Optional<MoneyMatch> money = InvoicePdfTextSupport.lastMoney(row.text());
            if (money.isEmpty()) {
                continue;
            }
            String prefix = row.text().substring(0, money.get().start());
            if (InvoicePdfTextSupport.canonical(prefix).equals(expectedCanonical)) {
                return money.get().amount();
            }
        }
        return null;
    }

    private static List<InvoiceLine> parseDetail(List<Row> rows, LocalDate billingPeriodEnd) {
        int start = -1;
        int end = rows.size();
        for (int i = 0; i < rows.size(); i++) {
            String canonical = InvoicePdfTextSupport.canonical(rows.get(i).text());
            if (start < 0 && canonical.contains("detalledefactura")) {
                start = i + 1;
            } else if (start >= 0 && (canonical.startsWith("informacionadicional")
                    || canonical.startsWith("informacion adicional")
                    || canonical.startsWith("detalledeconsumo"))) {
                end = i;
                break;
            }
        }
        if (start < 0) {
            // Sin sección explícita: se recorren todas las filas con importe.
            start = 0;
            end = rows.size();
        }
        List<InvoiceLine> lines = new ArrayList<>();
        for (int i = start; i < end; i++) {
            Row row = rows.get(i);
            Optional<Fragment> amountFragment = row.fragments().stream()
                    .filter(f -> InvoicePdfTextSupport.MONEY_FRAGMENT.matcher(
                            f.original().trim()).matches())
                    .reduce((left, right) -> right);
            if (amountFragment.isEmpty()) {
                continue;
            }
            BigDecimal amount = InvoicePdfTextSupport.parseDecimal(amountFragment.get().original());
            if (amount == null) {
                continue;
            }
            String leftText = row.fragments().stream()
                    .filter(f -> f.x() < 200.0)
                    .map(Fragment::original)
                    .reduce((a, b) -> a + " " + b)
                    .orElse("")
                    .trim();
            String detailText = row.fragments().stream()
                    .filter(f -> f.x() >= 200.0)
                    .filter(f -> !f.original().trim().equals(
                            amountFragment.get().original().trim()))
                    .map(Fragment::original)
                    .reduce((a, b) -> a + " " + b)
                    .orElse("")
                    .trim();
            String leftPlain = InvoicePdfTextSupport.plainLower(leftText);
            String detailPlain = InvoicePdfTextSupport.plainLower(detailText);

            InvoiceLineType type;
            String concept;
            if (leftPlain.startsWith("potencia facturada")) {
                if (detailPlain.startsWith("valle")) {
                    type = InvoiceLineType.POWER_VALLEY;
                    concept = "Potencia facturada Valle";
                } else if (detailPlain.startsWith("punta")) {
                    type = InvoiceLineType.POWER_PEAK;
                    concept = "Potencia facturada Punta";
                } else {
                    type = InvoiceLineType.POWER_PEAK;
                    concept = leftText;
                }
            } else if (leftPlain.isEmpty() && detailPlain.startsWith("valle")) {
                type = InvoiceLineType.POWER_VALLEY;
                concept = "Potencia facturada Valle";
            } else if (leftPlain.startsWith("total importe potencia")) {
                type = InvoiceLineType.POWER_TOTAL;
                concept = leftText;
            } else if (leftPlain.startsWith("energia consumida")) {
                type = InvoiceLineType.ENERGY_CONSUMPTION;
                concept = leftText;
            } else if (leftPlain.startsWith("descuento sobre consumo")) {
                type = InvoiceLineType.ENERGY_DISCOUNT;
                concept = leftText;
            } else if (leftPlain.startsWith("financiacion bono social fijo")) {
                type = InvoiceLineType.REGULATED_BONO_SOCIAL;
                concept = leftText;
            } else if (leftPlain.startsWith("impuesto sobre electricidad")) {
                type = InvoiceLineType.ELECTRICITY_TAX;
                concept = leftText;
            } else if (leftPlain.equals("total energia")) {
                type = InvoiceLineType.ENERGY_TOTAL;
                concept = leftText;
            } else if (leftPlain.startsWith("alquiler equipos medida")) {
                type = InvoiceLineType.SERVICE_METER_RENTAL;
                concept = leftText;
            } else if (leftPlain.startsWith("servicio urgencias electricas")) {
                type = InvoiceLineType.SERVICE_EMERGENCY_ELECTRIC;
                concept = leftText;
            } else if (leftPlain.startsWith("asistente smart hogar")) {
                type = InvoiceLineType.SERVICE_SMART_HOME;
                concept = leftText;
            } else if (leftPlain.startsWith("total servicios y otros conceptos")) {
                type = InvoiceLineType.SERVICES_TOTAL;
                concept = leftText;
            } else if (leftPlain.equals("importe total")) {
                type = InvoiceLineType.SUBTOTAL;
                concept = leftText;
            } else if (leftPlain.equals("iva")) {
                type = InvoiceLineType.VAT;
                concept = leftText;
            } else if (leftPlain.startsWith("total importe factura")) {
                type = InvoiceLineType.INVOICE_TOTAL;
                concept = leftText;
            } else {
                continue;
            }
            if (concept.isBlank()) {
                concept = type.name();
            }
            BigDecimal quantity = null;
            String unit = null;
            Matcher quantityMatcher = InvoicePdfTextSupport.QUANTITY_UNIT.matcher(detailText);
            if (quantityMatcher.find()) {
                quantity = InvoicePdfTextSupport.parseDecimal(quantityMatcher.group(1));
                unit = quantityMatcher.group(2);
            }
            BigDecimal unitPrice = null;
            Matcher priceMatcher = InvoicePdfTextSupport.UNIT_PRICE.matcher(detailText);
            if (priceMatcher.find()) {
                unitPrice = InvoicePdfTextSupport.parseDecimal(priceMatcher.group(1));
            }
            BigDecimal discountPercent = null;
            if (type == InvoiceLineType.ENERGY_DISCOUNT) {
                Matcher percentMatcher = InvoicePdfTextSupport.PERCENT.matcher(
                        leftText + " " + detailText);
                if (percentMatcher.find()) {
                    discountPercent =
                            InvoicePdfTextSupport.parseDecimal(percentMatcher.group(1));
                }
            }
            if (unit == null && (type == InvoiceLineType.VAT
                    || type == InvoiceLineType.ELECTRICITY_TAX) && detailPlain.contains("%")) {
                unit = "%";
            }
            LocalDate periodEndDate = billingPeriodEnd;
            if (type == InvoiceLineType.POWER_TOTAL) {
                Matcher dateMatcher = InvoicePdfTextSupport.DATE_IN_TEXT.matcher(leftText);
                if (dateMatcher.find()) {
                    LocalDate explicitEnd = InvoicePdfTextSupport.parseDate(
                            dateMatcher.group());
                    if (explicitEnd != null) {
                        periodEndDate = explicitEnd;
                    }
                }
            }
            try {
                lines.add(new InvoiceLine(
                        null,
                        null,
                        type,
                        concept,
                        null,
                        quantity,
                        unit,
                        unitPrice,
                        discountPercent,
                        null,
                        null,
                        null,
                        amount,
                        null,
                        periodEndDate,
                        lines.size()));
            } catch (IllegalArgumentException ex) {
                // Concepto o descuento no válidos: la línea se omite y la coherencia decide.
            }
        }
        return lines;
    }

    private static Optional<BigDecimal> amountOf(
            List<InvoiceLine> lines, InvoiceLineType type) {
        return lines.stream()
                .filter(line -> line.lineType() == type)
                .map(InvoiceLine::amount)
                .findFirst();
    }

    private static BigDecimal parseQuantity(String value) {
        if (value == null) {
            return null;
        }
        Matcher matcher = InvoicePdfTextSupport.NUMBER.matcher(value);
        return matcher.find()
                ? InvoicePdfTextSupport.parseDecimal(matcher.group())
                : null;
    }
}
