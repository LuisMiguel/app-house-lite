package com.apphouse.invoices.domain.service;

import com.apphouse.invoices.domain.model.IberdrolaInvoiceFailureReasons;
import com.apphouse.invoices.domain.model.IberdrolaInvoiceParseResult;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceLine;
import com.apphouse.invoices.domain.model.InvoiceLineType;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.model.PdfTextLine;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser de facturas eléctricas de Iberdrola a partir de líneas de texto con posición. Java puro,
 * sin PDFBox ni Spring. Normaliza etiquetas (acentos, mayúsculas, espacios, {@code Nº/N°} y puntos
 * de relleno), interpreta números y fechas españolas y valida la coherencia de totales.
 */
public class IberdrolaBillParser {

    private static final double ROW_TOLERANCE = 4.0;
    private static final double COLUMN_TOLERANCE = 50.0;
    private static final double BLOCK_MAX_GAP = 16.0;
    private static final double BLOCK_MAX_DISTANCE = 120.0;

    private static final Pattern MONEY_IN_TEXT = Pattern.compile(
            "(-?\\s*\\d{1,3}(?:\\.\\d{3})*,\\d{1,2}|-?\\s*\\d+,\\d{1,2})\\s*(?:€|EUR\\b)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MONEY_FRAGMENT = Pattern.compile(
            "^-?\\s*\\d{1,3}(?:\\.\\d{3})*,\\d{1,2}\\s*(?:€|EUR)?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(?:[.,]\\d+)?");
    private static final Pattern QUANTITY_UNIT = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(kWh|kW|meses|mes|días|dias|día|dia)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern UNIT_PRICE = Pattern.compile(
            "(\\d{1,3}(?:\\.\\d{3})*,\\d+|\\d+,\\d+)\\s*€\\s*/");
    private static final Pattern PERCENT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern DATE_IN_TEXT = Pattern.compile("\\d{1,2}/\\d{1,2}/\\d{4}");

    private static final DateTimeFormatter SLASH_DATE = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d/M/yyyy")
            .toFormatter(Locale.ROOT);
    private static final DateTimeFormatter SPANISH_LONG_DATE = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d 'de' MMMM 'de' yyyy")
            .toFormatter(Locale.forLanguageTag("es-ES"));

    public IberdrolaInvoiceParseResult parse(List<PdfTextLine> lines) {
        List<Fragment> fragments = toFragments(lines);
        if (fragments.isEmpty()) {
            return IberdrolaInvoiceParseResult.failure(
                    IberdrolaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        }
        if (fragments.stream().noneMatch(f -> f.plain().contains("iberdrola"))) {
            return IberdrolaInvoiceParseResult.failure(
                    IberdrolaInvoiceFailureReasons.NOT_IBERDROLA_INVOICE);
        }
        try {
            List<Row> rows = toRows(fragments);

            String holderName = extractBlockBelow(fragments, "titular", true);
            String supplyAddress = extractBlockBelow(fragments, "direccion de suministro", false);
            String contractedPlan = extractContractedPlan(fragments);
            String contractNumber = extractValueAfterLabel(fragments, "no de contrato");
            BigDecimal peakPowerKw = parseQuantity(extractValueAfterLabel(
                    fragments, "potencia punta"));
            BigDecimal valleyPowerKw = parseQuantity(extractValueAfterLabel(
                    fragments, "potencia valle"));

            String periodRaw = extractValueAfterLabel(fragments, "periodo de facturacion");
            List<LocalDate> periodDates = extractDates(periodRaw);
            LocalDate billingPeriodStart = periodDates.size() > 0 ? periodDates.get(0) : null;
            LocalDate billingPeriodEnd = periodDates.size() > 1 ? periodDates.get(1) : null;

            String invoiceNumber = extractValueAfterLabel(fragments, "no factura");
            Integer billedDays = parseInteger(extractValueAfterLabel(fragments, "dias facturados"));
            LocalDate issueDate = parseDate(extractValueAfterLabel(fragments, "fecha de emision"));
            LocalDate expectedPaymentDate = parseDate(extractValueAfterLabel(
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

    private static List<Fragment> toFragments(List<PdfTextLine> lines) {
        if (lines == null) {
            return List.of();
        }
        List<Fragment> fragments = new ArrayList<>();
        for (PdfTextLine line : lines) {
            if (line == null || line.text() == null || line.text().isBlank()) {
                continue;
            }
            fragments.add(new Fragment(
                    line.page(), line.x(), line.y(), line.text(), plainLower(line.text())));
        }
        fragments.sort(Comparator.comparingInt(Fragment::page)
                .thenComparingDouble(Fragment::y)
                .thenComparingDouble(Fragment::x));
        return fragments;
    }

    private static List<Row> toRows(List<Fragment> fragments) {
        List<Row> rows = new ArrayList<>();
        int index = 0;
        while (index < fragments.size()) {
            Fragment first = fragments.get(index);
            int page = first.page();
            double anchorY = first.y();
            List<Fragment> rowFragments = new ArrayList<>();
            int next = index;
            while (next < fragments.size()) {
                Fragment candidate = fragments.get(next);
                if (candidate.page() != page || candidate.y() - anchorY > ROW_TOLERANCE) {
                    break;
                }
                rowFragments.add(candidate);
                next++;
            }
            rowFragments.sort(Comparator.comparingDouble(Fragment::x));
            String text = rowFragments.stream()
                    .map(Fragment::original)
                    .reduce((left, right) -> left + " " + right)
                    .orElse("");
            rows.add(new Row(page, anchorY, rowFragments, text, plainLower(text)));
            index = next;
        }
        return rows;
    }

    private static String extractBlockBelow(
            List<Fragment> fragments, String label, boolean singleLine) {
        Fragment labelFragment = findLabel(fragments, label);
        if (labelFragment == null) {
            return null;
        }
        String after = afterColon(labelFragment.original());
        if (after != null && !singleLine) {
            return after;
        }
        List<Fragment> column = new ArrayList<>();
        for (Fragment fragment : fragments) {
            if (fragment.page() != labelFragment.page()) {
                continue;
            }
            if (fragment.y() <= labelFragment.y() + 1.0) {
                continue;
            }
            if (Math.abs(fragment.x() - labelFragment.x()) > COLUMN_TOLERANCE) {
                continue;
            }
            if (fragment.y() - labelFragment.y() > BLOCK_MAX_DISTANCE) {
                continue;
            }
            column.add(fragment);
        }
        column.sort(Comparator.comparingDouble(Fragment::y).thenComparingDouble(Fragment::x));
        List<String> values = new ArrayList<>();
        double previousY = labelFragment.y();
        for (Fragment candidate : column) {
            if (candidate.y() - previousY > BLOCK_MAX_GAP) {
                break;
            }
            if (isKnownLabel(candidate.plain())) {
                break;
            }
            values.add(candidate.original().trim());
            previousY = candidate.y();
            if (singleLine) {
                break;
            }
        }
        if (values.isEmpty()) {
            return null;
        }
        return String.join(", ", values);
    }

    private static String extractContractedPlan(List<Fragment> fragments) {
        for (Fragment fragment : fragments) {
            if (fragment.plain().startsWith("plan") && fragment.plain().contains("contratado")) {
                String original = fragment.original().trim();
                if (original.endsWith(":")) {
                    original = original.substring(0, original.length() - 1).trim();
                }
                return original.isBlank() ? null : original;
            }
        }
        return extractValueAfterLabel(fragments, "plan contratado");
    }

    private static String extractValueAfterLabel(List<Fragment> fragments, String label) {
        Fragment labelFragment = findLabel(fragments, label);
        if (labelFragment == null) {
            return null;
        }
        String after = afterColon(labelFragment.original());
        if (after != null && !after.isBlank()) {
            return after;
        }
        List<Fragment> candidates = new ArrayList<>();
        for (Fragment fragment : fragments) {
            if (fragment.page() != labelFragment.page()) {
                continue;
            }
            if (fragment.y() <= labelFragment.y() + 1.0) {
                continue;
            }
            if (Math.abs(fragment.x() - labelFragment.x()) > COLUMN_TOLERANCE) {
                continue;
            }
            if (fragment.y() - labelFragment.y() > BLOCK_MAX_DISTANCE) {
                continue;
            }
            candidates.add(fragment);
        }
        candidates.sort(Comparator.comparingDouble(Fragment::y).thenComparingDouble(Fragment::x));
        return candidates.isEmpty() ? null : candidates.get(0).original().trim();
    }

    private static Fragment findLabel(List<Fragment> fragments, String label) {
        for (Fragment fragment : fragments) {
            String plain = fragment.plain();
            if (plain.equals(label) || plain.startsWith(label + ":")
                    || plain.startsWith(label + " ")) {
                return fragment;
            }
        }
        return null;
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

    private static String afterColon(String text) {
        int colon = text.indexOf(':');
        if (colon < 0 || colon == text.length() - 1) {
            return null;
        }
        String value = text.substring(colon + 1).trim();
        return value.isEmpty() ? null : value;
    }

    private static BigDecimal summaryAmount(List<Row> rows, String label) {
        String expectedCanonical = canonical(label);
        for (Row row : rows) {
            Optional<MoneyMatch> money = lastMoney(row.text());
            if (money.isEmpty()) {
                continue;
            }
            String prefix = row.text().substring(0, money.get().start());
            if (canonical(prefix).equals(expectedCanonical)) {
                return money.get().amount();
            }
        }
        return null;
    }

    private static Optional<MoneyMatch> lastMoney(String text) {
        Matcher matcher = MONEY_IN_TEXT.matcher(text);
        MoneyMatch last = null;
        while (matcher.find()) {
            BigDecimal amount = parseDecimal(matcher.group(1));
            if (amount != null) {
                last = new MoneyMatch(amount, matcher.start());
            }
        }
        return Optional.ofNullable(last);
    }

    private static List<InvoiceLine> parseDetail(List<Row> rows, LocalDate billingPeriodEnd) {
        int start = -1;
        int end = rows.size();
        for (int i = 0; i < rows.size(); i++) {
            String canonical = canonical(rows.get(i).text());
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
                    .filter(f -> MONEY_FRAGMENT.matcher(f.original().trim()).matches())
                    .reduce((left, right) -> right);
            if (amountFragment.isEmpty()) {
                continue;
            }
            BigDecimal amount = parseDecimal(amountFragment.get().original());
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
                    .filter(f -> !f.original().trim().equals(amountFragment.get().original().trim()))
                    .map(Fragment::original)
                    .reduce((a, b) -> a + " " + b)
                    .orElse("")
                    .trim();
            String leftPlain = plainLower(leftText);
            String detailPlain = plainLower(detailText);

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
            Matcher quantityMatcher = QUANTITY_UNIT.matcher(detailText);
            if (quantityMatcher.find()) {
                quantity = parseDecimal(quantityMatcher.group(1));
                unit = quantityMatcher.group(2);
            }
            BigDecimal unitPrice = null;
            Matcher priceMatcher = UNIT_PRICE.matcher(detailText);
            if (priceMatcher.find()) {
                unitPrice = parseDecimal(priceMatcher.group(1));
            }
            BigDecimal discountPercent = null;
            if (type == InvoiceLineType.ENERGY_DISCOUNT) {
                Matcher percentMatcher = PERCENT.matcher(leftText + " " + detailText);
                if (percentMatcher.find()) {
                    discountPercent = parseDecimal(percentMatcher.group(1));
                }
            }
            if (unit == null && (type == InvoiceLineType.VAT
                    || type == InvoiceLineType.ELECTRICITY_TAX) && detailPlain.contains("%")) {
                unit = "%";
            }
            LocalDate periodEndDate = billingPeriodEnd;
            if (type == InvoiceLineType.POWER_TOTAL) {
                Matcher dateMatcher = DATE_IN_TEXT.matcher(leftText);
                if (dateMatcher.find()) {
                    LocalDate explicitEnd = parseDate(dateMatcher.group());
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
                        quantity,
                        unit,
                        unitPrice,
                        discountPercent,
                        amount,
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
        Matcher matcher = NUMBER.matcher(value);
        return matcher.find() ? parseDecimal(matcher.group()) : null;
    }

    private static Integer parseInteger(String value) {
        if (value == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("\\d+").matcher(value);
        return matcher.find() ? Integer.valueOf(matcher.group()) : null;
    }

    private static BigDecimal parseDecimal(String raw) {
        if (raw == null) {
            return null;
        }
        String cleaned = raw.replace("€", "")
                .replace("%", "")
                .replace("EUR", "")
                .replace("eur", "")
                .replace(" ", "")
                .replace("\u00A0", "")
                .replace("kWh", "")
                .replace("kW", "")
                .trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            if (cleaned.contains(",")) {
                cleaned = cleaned.replace(".", "").replace(',', '.');
            }
            return new BigDecimal(cleaned);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        for (DateTimeFormatter formatter : List.of(SLASH_DATE, SPANISH_LONG_DATE)) {
            try {
                return LocalDate.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
                // Se prueba el siguiente formato.
            }
        }
        return null;
    }

    private static List<LocalDate> extractDates(String raw) {
        List<LocalDate> dates = new ArrayList<>();
        if (raw == null) {
            return dates;
        }
        Matcher matcher = DATE_IN_TEXT.matcher(raw);
        while (matcher.find()) {
            LocalDate date = parseDate(matcher.group());
            if (date != null) {
                dates.add(date);
            }
        }
        return dates;
    }

    private static String plainLower(String value) {
        if (value == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String lowered = decomposed
                .replace('\u00A0', ' ')
                .toLowerCase(Locale.ROOT)
                .replace("n.º", "no")
                .replace("n.°", "no")
                .replace("nº", "no")
                .replace("n°", "no");
        return lowered
                .replace('º', 'o')
                .replace('°', 'o')
                .replace('ª', 'a')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String canonical(String value) {
        return plainLower(value).replaceAll("[^a-z0-9]", "");
    }

    private record Fragment(int page, double x, double y, String original, String plain) {
    }

    private record Row(
            int page, double y, List<Fragment> fragments, String text, String lowerText) {
    }

    private record MoneyMatch(BigDecimal amount, int start) {
    }
}
