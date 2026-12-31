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
import java.util.regex.Pattern;

/**
 * Parser de facturas eléctricas de Iberdrola a partir de líneas de texto con posición. Java puro,
 * sin PDFBox ni Spring. Normaliza líneas (espacios duros y repetidos), busca etiquetas por filas y
 * patrones, interpreta números y fechas españolas y valida la coherencia de totales.
 */
public class IberdrolaBillParser {

    private static final Pattern PERIOD_LABEL =
            Pattern.compile("periodo\\s*de\\s*facturacion");
    private static final Pattern INVOICE_NUMBER_LABEL =
            Pattern.compile("no\\s*factura(?![a-z])");
    private static final Pattern CONTRACT_LABEL =
            Pattern.compile("no\\s*de\\s*contrato(?![a-z])");
    private static final Pattern PEAK_LABEL =
            Pattern.compile("potencia\\s*punta");
    private static final Pattern VALLEY_LABEL =
            Pattern.compile("potencia\\s*valle");
    private static final Pattern BILLED_DAYS_LABEL =
            Pattern.compile("dias\\s*facturados");
    private static final Pattern ISSUE_DATE_LABEL =
            Pattern.compile("fecha\\s*de\\s*emision");
    private static final Pattern PAYMENT_DATE_LABEL =
            Pattern.compile("fecha\\s*prevista\\s*de\\s*cobro");
    private static final Pattern PLAN_LABEL_IN_TEXT = Pattern.compile(
            "\\bplan\\s+[^:]{0,80}?contratado(?![a-z])", Pattern.CASE_INSENSITIVE);

    private static final Pattern NEXT_HEADER_LABEL = Pattern.compile(
            "(?:titular|direccion\\s*de\\s*suministro|plan\\s+[^:]{0,80}?contratado"
                    + "|potencia\\s*punta|potencia\\s*valle|no\\s*de\\s*contrato"
                    + "|periodo\\s*de\\s*facturacion|no\\s*factura|dias\\s*facturados"
                    + "|fecha\\s*de\\s*emision|fecha\\s*prevista\\s*de\\s*cobro"
                    + "|resumen\\s*de\\s*factura|detalle\\s*de\\s*factura"
                    + "|informacion\\s*adicional)");
    private static final Pattern PERIOD_STOP_LABEL = Pattern.compile(
            "(?:dias\\s*facturados|fecha\\s*de\\s*emision|fecha\\s*prevista\\s*de\\s*cobro"
                    + "|resumen\\s*de\\s*factura|detalle\\s*de\\s*factura"
                    + "|informacion\\s*adicional)");

    private static final Pattern VALUE_TOKEN_LOWER =
            Pattern.compile("[a-z0-9][a-z0-9._/-]*");
    private static final Pattern VALUE_TOKEN_ORIGINAL =
            Pattern.compile("[A-Za-z0-9][A-Za-z0-9._/-]*");
    private static final Pattern SPANISH_LONG_DATE =
            Pattern.compile("\\d{1,2}\\s+de\\s+[a-z]+\\s+de\\s+\\d{4}");

    private static final Pattern DETAIL_POWER_FACTURADA =
            Pattern.compile("^potencia\\s*facturada(?![a-z])");
    private static final Pattern DETAIL_VALLEY_ONLY =
            Pattern.compile("^valle(?![a-z])");
    private static final Pattern DETAIL_PEAK_ONLY =
            Pattern.compile("^punta(?![a-z])");
    private static final Pattern DETAIL_POWER_TOTAL = Pattern.compile(
            "^total\\s*importe\\s*potencia"
                    + "(?:\\s*hasta\\s*\\d{1,2}/\\d{1,2}/\\d{4})?(?![a-z])");
    private static final Pattern DETAIL_ENERGY_CONSUMPTION =
            Pattern.compile("^energia\\s*consumida(?![a-z])");
    private static final Pattern DETAIL_ENERGY_DISCOUNT = Pattern.compile(
            "^descuento\\s*sobre\\s*consumo(?:\\s+\\d+(?:[.,]\\d+)?%)?(?![a-z])");
    private static final Pattern DETAIL_BONO_SOCIAL =
            Pattern.compile("^financiacion\\s*bono\\s*social(?:\\s*fijo)?(?![a-z])");
    private static final Pattern DETAIL_ELECTRICITY_TAX =
            Pattern.compile("^impuesto\\s*sobre\\s*electricidad(?![a-z])");
    private static final Pattern DETAIL_ENERGY_TOTAL =
            Pattern.compile("^total\\s*energia(?![a-z])");
    private static final Pattern DETAIL_METER_RENTAL =
            Pattern.compile("^alquiler\\s*equipos\\s*medida(?![a-z])");
    private static final Pattern DETAIL_EMERGENCY_ELECTRIC =
            Pattern.compile("^servicio\\s*urgencias\\s*electricas(?![a-z])");
    private static final Pattern DETAIL_SMART_HOME =
            Pattern.compile("^asistente\\s*smart\\s*hogar(?![a-z])");
    private static final Pattern DETAIL_SERVICES_TOTAL =
            Pattern.compile("^total\\s*servicios\\s*y\\s*otros\\s*conceptos(?![a-z])");
    private static final Pattern DETAIL_SUBTOTAL =
            Pattern.compile("^importe\\s*total(?![a-z0-9.])");
    private static final Pattern DETAIL_VAT = Pattern.compile(
            "^iva(?:\\s*reducido)?(?:\\s*\\(\\s*\\*\\s*\\))?(?![a-z0-9.])");
    private static final Pattern DETAIL_INVOICE_TOTAL =
            Pattern.compile("^total\\s*importe\\s*factura(?![a-z0-9.])");

    public IberdrolaInvoiceParseResult parse(List<PdfTextLine> lines) {
        List<PdfTextLine> normalizedLines = normalizeLines(lines);
        List<Fragment> fragments = InvoicePdfTextSupport.toFragments(normalizedLines);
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
            String contractedPlan = extractContractedPlan(rows, fragments);
            String contractNumber = extractContractNumber(rows, fragments);
            BigDecimal peakPowerKw = extractQuantityField(
                    rows, fragments, PEAK_LABEL, "potencia punta");
            BigDecimal valleyPowerKw = extractQuantityField(
                    rows, fragments, VALLEY_LABEL, "potencia valle");

            List<LocalDate> periodDates = extractPeriodDates(rows);
            LocalDate billingPeriodStart =
                    periodDates.size() > 0 ? periodDates.get(0) : null;
            LocalDate billingPeriodEnd =
                    periodDates.size() > 1 ? periodDates.get(1) : null;

            String invoiceNumber = extractInvoiceNumber(rows);
            Integer billedDays = extractBilledDays(rows, fragments);
            LocalDate issueDate = extractDateField(
                    rows, fragments, ISSUE_DATE_LABEL, "fecha de emision");
            LocalDate expectedPaymentDate = extractDateField(
                    rows, fragments, PAYMENT_DATE_LABEL, "fecha prevista de cobro");

            BigDecimal energyAmount = summaryAmount(rows, "energia");
            BigDecimal energyDiscountAmount = summaryAmount(rows, "descuentos energia");
            BigDecimal regulatedChargesAmount = summaryAmount(rows, "cargos normativos");
            BigDecimal servicesOtherAmount = summaryAmount(rows, "servicios y otros conceptos");
            BigDecimal vatAmount = summaryAmount(rows, "iva");
            BigDecimal totalAmount = summaryAmount(rows, "total");

            if (billingPeriodStart == null || billingPeriodEnd == null
                    || invoiceNumber == null || invoiceNumber.isBlank()
                    || issueDate == null || totalAmount == null) {
                return IberdrolaInvoiceParseResult.failure(
                        IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
            }

            List<InvoiceLine> invoiceLines = parseDetail(rows, billingPeriodEnd);
            Optional<BigDecimal> subtotal = amountOf(invoiceLines, InvoiceLineType.SUBTOTAL);
            Optional<BigDecimal> detailTotal =
                    amountOf(invoiceLines, InvoiceLineType.INVOICE_TOTAL);
            if (subtotal.isEmpty() || detailTotal.isEmpty()) {
                return IberdrolaInvoiceParseResult.failure(
                        IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
            }
            BigDecimal vatSum = invoiceLines.stream()
                    .filter(line -> line.lineType() == InvoiceLineType.VAT)
                    .map(InvoiceLine::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (subtotal.get().add(vatSum).compareTo(detailTotal.get()) != 0
                    || totalAmount.compareTo(detailTotal.get()) != 0) {
                return IberdrolaInvoiceParseResult.failure(
                        IberdrolaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
            }
            addDefaultEnergyConsumptionLine(invoiceLines, billingPeriodEnd);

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

    private static List<PdfTextLine> normalizeLines(List<PdfTextLine> lines) {
        if (lines == null) {
            return List.of();
        }
        List<PdfTextLine> normalized = new ArrayList<>();
        for (PdfTextLine line : lines) {
            if (line == null || line.text() == null) {
                continue;
            }
            String text = line.text()
                    .replace('\u00A0', ' ')
                    .replace('\u2007', ' ')
                    .replace('\u202F', ' ');
            String collapsed = InvoicePdfTextSupport.collapseSpaces(text);
            if (collapsed == null) {
                continue;
            }
            normalized.add(new PdfTextLine(line.page(), line.x(), line.y(), collapsed));
        }
        return normalized;
    }

    private static String extractContractedPlan(List<Row> rows, List<Fragment> fragments) {
        for (Row row : rows) {
            Matcher matcher = PLAN_LABEL_IN_TEXT.matcher(row.text());
            if (matcher.find()) {
                String value = matcher.group().trim();
                if (value.endsWith(":")) {
                    value = value.substring(0, value.length() - 1).trim();
                }
                if (!value.isBlank()) {
                    return value;
                }
            }
        }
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

    private static String extractContractNumber(List<Row> rows, List<Fragment> fragments) {
        Optional<RowLabel> label = findLabelRow(rows, CONTRACT_LABEL);
        if (label.isPresent()) {
            Row row = rows.get(label.get().rowIndex());
            String rest = sameRowRest(row, label.get().endIndex());
            String token = firstValueToken(rest, row.text(), false);
            if (token != null) {
                return token.trim();
            }
            token = lookupNextRowToken(rows, label.get().rowIndex());
            if (token != null) {
                return token.trim();
            }
        }
        String fallback = InvoicePdfTextSupport.extractValueAfterLabel(
                fragments, "no de contrato");
        return fallback == null ? null : fallback.trim();
    }

    private static BigDecimal extractQuantityField(
            List<Row> rows,
            List<Fragment> fragments,
            Pattern label,
            String supportLabel) {
        Optional<RowLabel> match = findLabelRow(rows, label);
        if (match.isPresent()) {
            Row row = rows.get(match.get().rowIndex());
            String rest = sameRowRest(row, match.get().endIndex());
            BigDecimal quantity = parseQuantity(rest);
            if (quantity != null) {
                return quantity;
            }
            for (int offset = 1; offset <= 2; offset++) {
                int index = match.get().rowIndex() + offset;
                if (index >= rows.size()) {
                    break;
                }
                Row candidate = rows.get(index);
                if (NEXT_HEADER_LABEL.matcher(candidate.lowerText()).find()) {
                    break;
                }
                quantity = parseQuantity(candidate.lowerText());
                if (quantity != null) {
                    return quantity;
                }
            }
        }
        return parseQuantity(
                InvoicePdfTextSupport.extractValueAfterLabel(fragments, supportLabel));
    }

    private static List<LocalDate> extractPeriodDates(List<Row> rows) {
        Optional<RowLabel> label = findLabelRow(rows, PERIOD_LABEL);
        if (label.isEmpty()) {
            return List.of();
        }
        Row labelRow = rows.get(label.get().rowIndex());
        List<LocalDate> dates = InvoicePdfTextSupport.extractDates(
                sameRowRest(labelRow, label.get().endIndex()));
        if (dates.size() >= 2) {
            return dates;
        }
        for (int offset = 1; offset <= 2; offset++) {
            int index = label.get().rowIndex() + offset;
            if (index >= rows.size()) {
                break;
            }
            Row candidate = rows.get(index);
            if (PERIOD_STOP_LABEL.matcher(candidate.lowerText()).find()) {
                break;
            }
            dates.addAll(InvoicePdfTextSupport.extractDates(candidate.lowerText()));
            if (dates.size() >= 2) {
                break;
            }
        }
        return dates;
    }

    private static String extractInvoiceNumber(List<Row> rows) {
        Optional<RowLabel> label = findLabelRow(rows, INVOICE_NUMBER_LABEL);
        if (label.isEmpty()) {
            return null;
        }
        Row labelRow = rows.get(label.get().rowIndex());
        String rest = sameRowRest(labelRow, label.get().endIndex());
        String token = firstValueToken(rest, labelRow.text(), false);
        if (token != null) {
            return token.trim();
        }
        token = lookupNextRowToken(rows, label.get().rowIndex());
        return token == null ? null : token.trim();
    }

    private static String lookupNextRowToken(List<Row> rows, int labelRowIndex) {
        for (int offset = 1; offset <= 2; offset++) {
            int index = labelRowIndex + offset;
            if (index >= rows.size()) {
                break;
            }
            Row candidate = rows.get(index);
            if (NEXT_HEADER_LABEL.matcher(candidate.lowerText()).find()) {
                break;
            }
            String token = firstValueToken(candidate.lowerText(), candidate.text(), true);
            if (token != null) {
                return token;
            }
        }
        return null;
    }

    private static Integer extractBilledDays(List<Row> rows, List<Fragment> fragments) {
        Optional<RowLabel> label = findLabelRow(rows, BILLED_DAYS_LABEL);
        if (label.isPresent()) {
            Row row = rows.get(label.get().rowIndex());
            Integer inline = InvoicePdfTextSupport.parseInteger(
                    sameRowRest(row, label.get().endIndex()));
            if (inline != null) {
                return inline;
            }
            Integer coordinate = InvoicePdfTextSupport.parseInteger(
                    InvoicePdfTextSupport.extractValueAfterLabel(fragments, "dias facturados"));
            if (coordinate != null) {
                return coordinate;
            }
            for (int offset = 1; offset <= 2; offset++) {
                int index = label.get().rowIndex() + offset;
                if (index >= rows.size()) {
                    break;
                }
                Row candidate = rows.get(index);
                if (NEXT_HEADER_LABEL.matcher(candidate.lowerText()).find()) {
                    break;
                }
                Integer value = InvoicePdfTextSupport.parseInteger(candidate.lowerText());
                if (value != null) {
                    return value;
                }
            }
        }
        return InvoicePdfTextSupport.parseInteger(
                InvoicePdfTextSupport.extractValueAfterLabel(fragments, "dias facturados"));
    }

    private static LocalDate extractDateField(
            List<Row> rows,
            List<Fragment> fragments,
            Pattern label,
            String supportLabel) {
        Optional<RowLabel> match = findLabelRow(rows, label);
        if (match.isPresent()) {
            Row row = rows.get(match.get().rowIndex());
            LocalDate inline = extractDateFromText(
                    sameRowRest(row, match.get().endIndex()));
            if (inline != null) {
                return inline;
            }
            for (int offset = 1; offset <= 2; offset++) {
                int index = match.get().rowIndex() + offset;
                if (index >= rows.size()) {
                    break;
                }
                Row candidate = rows.get(index);
                if (NEXT_HEADER_LABEL.matcher(candidate.lowerText()).find()) {
                    break;
                }
                LocalDate value = extractDateFromText(candidate.lowerText());
                if (value != null) {
                    return value;
                }
            }
        }
        return extractDateFromText(
                InvoicePdfTextSupport.extractValueAfterLabel(fragments, supportLabel));
    }

    private static LocalDate extractDateFromText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        Matcher slash = InvoicePdfTextSupport.DATE_IN_TEXT.matcher(value);
        if (slash.find()) {
            LocalDate parsed = InvoicePdfTextSupport.parseDate(slash.group());
            if (parsed != null) {
                return parsed;
            }
        }
        Matcher longDate = SPANISH_LONG_DATE.matcher(
                InvoicePdfTextSupport.plainLower(value));
        if (longDate.find()) {
            return InvoicePdfTextSupport.parseDate(longDate.group());
        }
        return null;
    }

    private static BigDecimal summaryAmount(List<Row> rows, String label) {
        String expectedCanonical = InvoicePdfTextSupport.canonical(label);
        for (Row row : rows) {
            Optional<MoneyMatch> money = InvoicePdfTextSupport.lastMoney(row.text());
            if (money.isEmpty()) {
                continue;
            }
            String prefix = row.text().substring(0, money.get().start());
            String prefixCanonical = InvoicePdfTextSupport.canonical(prefix);
            if (prefixCanonical.equals(expectedCanonical)
                    || ("iva".equals(expectedCanonical)
                            && prefixCanonical.startsWith("iva"))) {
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
            } else if (start >= 0 && (canonical.contains("informacionadicional")
                    || canonical.contains("detalledeconsumo"))) {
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
            BigDecimal amount = detailAmount(row);
            if (amount == null) {
                continue;
            }
            DetectedConcept detected = detectDetailConcept(row.text(), row.lowerText());
            if (detected == null) {
                continue;
            }
            InvoiceLineType type = detected.type();
            String concept = detected.concept() == null || detected.concept().isBlank()
                    ? type.name()
                    : detected.concept();
            String rowText = row.text();
            String rowPlain = row.lowerText();
            BigDecimal quantity = null;
            String unit = null;
            Matcher quantityMatcher = InvoicePdfTextSupport.QUANTITY_UNIT.matcher(rowText);
            if (quantityMatcher.find()) {
                quantity = InvoicePdfTextSupport.parseDecimal(quantityMatcher.group(1));
                unit = quantityMatcher.group(2);
            }
            BigDecimal unitPrice = null;
            Matcher priceMatcher = InvoicePdfTextSupport.UNIT_PRICE.matcher(rowText);
            if (priceMatcher.find()) {
                unitPrice = InvoicePdfTextSupport.parseDecimal(priceMatcher.group(1));
            }
            BigDecimal discountPercent = null;
            if (type == InvoiceLineType.ENERGY_DISCOUNT) {
                Matcher percentMatcher = InvoicePdfTextSupport.PERCENT.matcher(rowText);
                if (percentMatcher.find()) {
                    discountPercent =
                            InvoicePdfTextSupport.parseDecimal(percentMatcher.group(1));
                }
            }
            if (unit == null && (type == InvoiceLineType.VAT
                    || type == InvoiceLineType.ELECTRICITY_TAX) && rowPlain.contains("%")) {
                unit = "%";
            }
            LocalDate periodEndDate = billingPeriodEnd;
            if (type == InvoiceLineType.POWER_TOTAL) {
                Matcher dateMatcher = InvoicePdfTextSupport.DATE_IN_TEXT.matcher(rowText);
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

    private static BigDecimal detailAmount(Row row) {
        Optional<MoneyMatch> money = InvoicePdfTextSupport.lastMoney(row.text());
        if (money.isPresent()) {
            return money.get().amount();
        }
        BigDecimal amount = null;
        for (Fragment fragment : row.fragments()) {
            String trimmed = fragment.original().trim();
            if (InvoicePdfTextSupport.MONEY_FRAGMENT.matcher(trimmed).matches()) {
                BigDecimal parsed = InvoicePdfTextSupport.parseDecimal(trimmed);
                if (parsed != null) {
                    amount = parsed;
                }
            }
        }
        return amount;
    }

    private static DetectedConcept detectDetailConcept(String rowText, String rowPlain) {
        Matcher matcher;
        if ((matcher = DETAIL_POWER_FACTURADA.matcher(rowPlain)).find()) {
            if (rowPlain.contains("valle")) {
                return new DetectedConcept(
                        InvoiceLineType.POWER_VALLEY, "Potencia facturada Valle");
            }
            if (rowPlain.contains("punta")) {
                return new DetectedConcept(
                        InvoiceLineType.POWER_PEAK, "Potencia facturada Punta");
            }
            return new DetectedConcept(
                    InvoiceLineType.POWER_PEAK, conceptAt(rowText, matcher.end()));
        }
        if (DETAIL_VALLEY_ONLY.matcher(rowPlain).find()) {
            return new DetectedConcept(
                    InvoiceLineType.POWER_VALLEY, "Potencia facturada Valle");
        }
        if (DETAIL_PEAK_ONLY.matcher(rowPlain).find()) {
            return new DetectedConcept(
                    InvoiceLineType.POWER_PEAK, "Potencia facturada Punta");
        }
        if ((matcher = DETAIL_POWER_TOTAL.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.POWER_TOTAL, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_ENERGY_CONSUMPTION.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.ENERGY_CONSUMPTION, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_ENERGY_DISCOUNT.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.ENERGY_DISCOUNT, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_BONO_SOCIAL.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.REGULATED_BONO_SOCIAL, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_ELECTRICITY_TAX.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.ELECTRICITY_TAX, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_ENERGY_TOTAL.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.ENERGY_TOTAL, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_METER_RENTAL.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.SERVICE_METER_RENTAL, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_EMERGENCY_ELECTRIC.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.SERVICE_EMERGENCY_ELECTRIC,
                    conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_SMART_HOME.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.SERVICE_SMART_HOME, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_SERVICES_TOTAL.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.SERVICES_TOTAL, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_SUBTOTAL.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.SUBTOTAL, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_VAT.matcher(rowPlain)).find()) {
            return new DetectedConcept(InvoiceLineType.VAT, conceptAt(rowText, matcher.end()));
        }
        if ((matcher = DETAIL_INVOICE_TOTAL.matcher(rowPlain)).find()) {
            return new DetectedConcept(
                    InvoiceLineType.INVOICE_TOTAL, conceptAt(rowText, matcher.end()));
        }
        return null;
    }

    private static String conceptAt(String rowText, int endIndex) {
        int end = Math.min(endIndex, rowText.length());
        return rowText.substring(0, end).trim();
    }

    private static void addDefaultEnergyConsumptionLine(
            List<InvoiceLine> lines, LocalDate billingPeriodEnd) {
        boolean present = lines.stream()
                .anyMatch(line -> line.lineType() == InvoiceLineType.ENERGY_CONSUMPTION);
        if (present) {
            return;
        }
        lines.add(new InvoiceLine(
                null,
                null,
                InvoiceLineType.ENERGY_CONSUMPTION,
                "Energía consumida",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                BigDecimal.ZERO,
                null,
                billingPeriodEnd,
                lines.size()));
    }

    private static Optional<RowLabel> findLabelRow(List<Row> rows, Pattern label) {
        for (int i = 0; i < rows.size(); i++) {
            Matcher matcher = label.matcher(rows.get(i).lowerText());
            if (matcher.find()) {
                return Optional.of(new RowLabel(i, matcher.end()));
            }
        }
        return Optional.empty();
    }

    private static String sameRowRest(Row row, int endIndex) {
        String lower = row.lowerText();
        if (endIndex >= lower.length()) {
            return "";
        }
        String rest = lower.substring(endIndex);
        Matcher next = NEXT_HEADER_LABEL.matcher(rest);
        if (next.find()) {
            rest = rest.substring(0, next.start());
        }
        return rest.replaceFirst("^[\\s:;,.\\-]+", "").trim();
    }

    private static String firstValueToken(
            String lowerValue, String originalRowText, boolean skipShortNumbers) {
        Matcher matcher = VALUE_TOKEN_LOWER.matcher(lowerValue);
        while (matcher.find()) {
            String token = matcher.group();
            if (InvoicePdfTextSupport.DATE_IN_TEXT.matcher(token).matches()) {
                continue;
            }
            if (skipShortNumbers && token.matches("\\d{1,2}")) {
                continue;
            }
            return findOriginalToken(originalRowText, token);
        }
        return null;
    }

    private static String findOriginalToken(String originalRowText, String lowerToken) {
        Matcher matcher = VALUE_TOKEN_ORIGINAL.matcher(originalRowText);
        while (matcher.find()) {
            String candidate = matcher.group();
            if (InvoicePdfTextSupport.plainLower(candidate).equals(lowerToken)) {
                return candidate;
            }
        }
        return lowerToken;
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

    private record RowLabel(int rowIndex, int endIndex) {
    }

    private record DetectedConcept(InvoiceLineType type, String concept) {
    }
}
