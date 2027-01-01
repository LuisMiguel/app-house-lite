package com.apphouse.invoices.domain.service;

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
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.Fragment;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.MoneyMatch;
import com.apphouse.invoices.domain.service.InvoicePdfTextSupport.Row;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser de facturas de Aqualia (agua y basura en un mismo PDF) a partir de líneas de texto con
 * posición. Java puro, sin PDFBox ni Spring. Extrae datos del contrato, contador, lecturas,
 * bloques de consumo, conceptos con impuestos y totales, y devuelve un documento con dos facturas.
 */
public class AqualiaBillParser {

    private static final Pattern CIF_PATTERN = Pattern.compile("\\b([A-Z]\\d{7}[A-Z0-9])\\b");
    private static final Pattern INVOICE_NUMBER_PATTERN = Pattern.compile(
            "factura\\s+n\\s*+[º°o.]++\\s*+(?::\\s*+)?([A-Za-z0-9/-]+)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
                    | Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern CONTRACT_NUMBER_PATTERN = Pattern.compile(
            "\\bn\\s*+[º°o.]++\\s*+(?::\\s*+)?(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
                    | Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern USERS_SUFFIX_PATTERN = Pattern.compile(
            "(?<=\\s)usuarios\\s*+(?::\\s*+)?(\\d+)\\s*+\\z",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
                    | Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern USERS_IN_FRAGMENT_PATTERN = Pattern.compile(
            "usuarios\\s*+(?::\\s*+)?(\\d+)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
                    | Pattern.UNICODE_CHARACTER_CLASS);
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final double COLUMN_MARGIN = 20.0;
    private static final double COLUMN_CLUSTER_GAP = 20.0;
    private static final double COLUMN_MATCH_TOLERANCE = 30.0;

    public AqualiaInvoiceParseResult parse(List<PdfTextLine> lines) {
        List<Fragment> fragments = InvoicePdfTextSupport.toFragments(lines);
        if (fragments.isEmpty()) {
            return AqualiaInvoiceParseResult.failure(
                    AqualiaInvoiceFailureReasons.PDF_TEXT_UNAVAILABLE);
        }
        if (fragments.stream().noneMatch(f -> f.plain().contains("aqualia"))) {
            return AqualiaInvoiceParseResult.failure(
                    AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        }
        try {
            return AqualiaInvoiceParseResult.success(parseDocument(fragments));
        } catch (TotalsMismatchException ex) {
            return AqualiaInvoiceParseResult.failure(
                    AqualiaInvoiceFailureReasons.INVOICE_TOTALS_MISMATCH);
        } catch (RuntimeException ex) {
            return AqualiaInvoiceParseResult.failure(
                    AqualiaInvoiceFailureReasons.NOT_AQUALIA_INVOICE);
        }
    }

    private InvoiceDocument parseDocument(List<Fragment> fragments) {
        List<Row> rows = InvoicePdfTextSupport.toRows(fragments);
        IssuerInfo waterIssuer = null;
        IssuerInfo wasteIssuer = null;
        for (Fragment fragment : fragments) {
            IssuerInfo issuer = parseIssuer(fragment);
            if (issuer == null) {
                continue;
            }
            if (fragment.plain().contains("aqualia")) {
                if (waterIssuer == null) {
                    waterIssuer = issuer;
                }
            } else if (fragment.plain().contains("ayto")
                    || fragment.plain().contains("ayuntamiento")) {
                if (wasteIssuer == null) {
                    wasteIssuer = issuer;
                }
            }
        }
        if (waterIssuer == null || wasteIssuer == null) {
            throw new IllegalArgumentException("Invoice issuers not found");
        }

        List<NumberOccurrence> occurrences = findInvoiceNumberOccurrences(fragments);
        Set<String> waterNumbers = new LinkedHashSet<>();
        Set<String> wasteNumbers = new LinkedHashSet<>();
        for (NumberOccurrence occurrence : occurrences) {
            String plain = occurrence.fragment().plain();
            if (plain.contains("aqualia")) {
                waterNumbers.add(occurrence.number());
            } else if (plain.contains("ayto") || plain.contains("ayuntamiento")) {
                wasteNumbers.add(occurrence.number());
            } else if (nearerWater(occurrence.fragment(), waterIssuer, wasteIssuer)) {
                waterNumbers.add(occurrence.number());
            } else {
                wasteNumbers.add(occurrence.number());
            }
        }
        if (waterNumbers.size() != 1 || wasteNumbers.size() != 1) {
            throw new IllegalArgumentException("Invalid invoice numbers");
        }
        String waterNumber = waterNumbers.iterator().next();
        String wasteNumber = wasteNumbers.iterator().next();
        if (waterNumber.isBlank() || wasteNumber.isBlank() || waterNumber.equals(wasteNumber)) {
            throw new IllegalArgumentException("Invoice numbers must be different");
        }

        String documentNumber = required(labelValue(fragments, "documento"));
        LocalDate issueDate = InvoicePdfTextSupport.parseDate(
                labelValue(fragments, "fecha de emision"));
        if (issueDate == null) {
            throw new IllegalArgumentException("Missing issue date");
        }
        String holderName = required(labelValue(fragments, "titular"));
        String address = required(labelValue(fragments, "direccion"));
        String population = required(labelValue(fragments, "poblacion"));
        String supplyAddress = InvoicePdfTextSupport.collapseSpaces(address + ", " + population);
        String contractNumber = required(extractContractNumber(fragments));
        String billingPeriodLabel = required(labelValue(fragments, "facturacion"));
        BigDecimal paymentTotal = extractTotalToPay(fragments);
        if (paymentTotal == null) {
            throw new IllegalArgumentException("Missing total to pay");
        }

        String meterNumber = labelValue(fragments, "numero contador");
        String caliber = labelValue(fragments, "calibre");
        BigDecimal maxFlowM3h = InvoicePdfTextSupport.parseDecimal(
                labelValue(fragments, "caudal perm(m3/h)"));
        String meterType = labelValue(fragments, "tipo de contador");
        ReadingRow previousReading = readingRow(rows, "lectura anterior");
        ReadingRow currentReading = readingRow(rows, "lectura actual");
        BigDecimal consumptionM3 = InvoicePdfTextSupport.parseDecimal(
                rowValue(rows, "consumo", null));
        String readingType = rowValue(rows, "tipo", null);
        Integer billedDays = InvoicePdfTextSupport.parseInteger(
                rowValue(rows, "dias", null));
        String tariff = rowValue(rows, "tarifa", null);
        String category = rowValue(rows, "cat.", null);
        String activityRaw = rowValue(rows, "actividad ppal.", null);
        String mainActivity = activityRaw;
        Integer users = InvoicePdfTextSupport.parseInteger(rowValue(rows, "usuarios", null));
        if (activityRaw != null) {
            UsersSuffix usersSuffix = matchUsersSuffix(activityRaw);
            if (usersSuffix != null) {
                mainActivity = usersSuffix.activity();
                if (users == null) {
                    users = Integer.valueOf(usersSuffix.users());
                }
            }
        }
        if (users == null) {
            users = extractUsers(fragments);
        }
        BigDecimal averageDailyConsumptionM3 = InvoicePdfTextSupport.parseDecimal(
                labelValue(fragments, "consumo medio diario"));
        BigDecimal averageDailyAmount = InvoicePdfTextSupport.parseDecimal(
                labelValue(fragments, "importe medio diario"));

        List<Block> blocks = parseBlocks(rows);
        if (blocks.isEmpty()) {
            throw new IllegalArgumentException("Missing consumption blocks");
        }
        List<Integer> conceptHeaders = conceptHeaderIndexes(rows);
        if (conceptHeaders.size() < 2) {
            throw new IllegalArgumentException("Missing concept sections");
        }
        Section waterSection = parseSection(rows, conceptHeaders.get(0));
        Section wasteSection = parseSection(rows, conceptHeaders.get(1));
        validateSection(waterSection);
        validateSection(wasteSection);

        Totals waterTotals = waterSection.totals();
        Totals wasteTotals = wasteSection.totals();
        if (waterTotals.total().add(wasteTotals.total()).compareTo(paymentTotal) != 0) {
            throw new TotalsMismatchException();
        }

        WaterInvoiceDetail waterDetail = new WaterInvoiceDetail(
                billingPeriodLabel,
                meterNumber,
                caliber,
                maxFlowM3h,
                meterType,
                previousReading.reading(),
                previousReading.date(),
                currentReading.reading(),
                currentReading.date(),
                consumptionM3,
                readingType,
                billedDays,
                tariff,
                category,
                mainActivity,
                users,
                averageDailyConsumptionM3,
                averageDailyAmount);

        List<InvoiceLine> waterLines = buildWaterLines(blocks, waterSection, waterTotals, paymentTotal);
        List<InvoiceLine> wasteLines = buildWasteLines(wasteSection, wasteTotals);

        Invoice waterInvoice = buildInvoice(
                InvoiceType.WATER,
                waterNumber,
                documentNumber,
                waterIssuer,
                holderName,
                supplyAddress,
                contractNumber,
                billedDays,
                issueDate,
                waterTotals.vat(),
                waterTotals.total(),
                paymentTotal);
        Invoice wasteInvoice = buildInvoice(
                InvoiceType.WASTE,
                wasteNumber,
                documentNumber,
                wasteIssuer,
                holderName,
                supplyAddress,
                contractNumber,
                billedDays,
                issueDate,
                wasteTotals.vat(),
                wasteTotals.total(),
                paymentTotal);

        return new InvoiceDocument(List.of(
                new InvoiceDraft(waterInvoice, waterLines, waterDetail),
                new InvoiceDraft(wasteInvoice, wasteLines, null)));
    }

    private static Invoice buildInvoice(
            InvoiceType type,
            String invoiceNumber,
            String documentNumber,
            IssuerInfo issuer,
            String holderName,
            String supplyAddress,
            String contractNumber,
            Integer billedDays,
            LocalDate issueDate,
            BigDecimal vatAmount,
            BigDecimal totalAmount,
            BigDecimal paymentTotalAmount) {
        return new Invoice(
                null,
                null,
                InvoiceSupplier.AQUALIA,
                type,
                invoiceNumber,
                documentNumber,
                issuer.name(),
                issuer.taxId(),
                holderName,
                supplyAddress,
                null,
                contractNumber,
                null,
                null,
                null,
                null,
                billedDays,
                issueDate,
                null,
                null,
                null,
                null,
                null,
                vatAmount,
                totalAmount,
                paymentTotalAmount,
                "EUR",
                null,
                null,
                null,
                null);
    }

    private static List<InvoiceLine> buildWaterLines(
            List<Block> blocks, Section waterSection, Totals waterTotals, BigDecimal paymentTotal) {
        ConceptRow consumptionConcept = findConcept(waterSection, "consumo de agua");
        if (consumptionConcept == null) {
            throw new IllegalArgumentException("Missing water consumption concept");
        }
        TaxInfo consumptionTax = taxFor(consumptionConcept);
        List<InvoiceLine> lines = new ArrayList<>();
        for (Block block : blocks) {
            String concept = blocks.size() == 1
                    ? "CONSUMO DE AGUA"
                    : "CONSUMO DE AGUA BLOQUE " + block.number();
            TaxInfo tax = blocks.size() == 1
                    ? consumptionTax
                    : taxForBlock(block, consumptionConcept.vatRate());
            lines.add(line(
                    InvoiceLineType.WATER_CONSUMPTION,
                    concept,
                    block.limit(),
                    block.m3(),
                    "m3",
                    block.euroPerM3(),
                    block.amount(),
                    tax,
                    lines.size()));
        }
        ConceptRow canon = findConcept(waterSection, "canon de contador");
        if (canon != null) {
            lines.add(line(
                    InvoiceLineType.METER_CANON,
                    conceptLabel(canon.label(), "CANON DE CONTADOR"),
                    null,
                    null,
                    null,
                    null,
                    canon.amount(),
                    taxFor(canon),
                    lines.size()));
        }
        ConceptRow connection = findConcept(waterSection, "acometida");
        if (connection != null) {
            lines.add(line(
                    InvoiceLineType.SUPPLY_CONNECTION,
                    conceptLabel(connection.label(), "ACOMETIDA ABASTECIMIENTO"),
                    null,
                    null,
                    null,
                    null,
                    connection.amount(),
                    taxFor(connection),
                    lines.size()));
        }
        lines.add(line(
                InvoiceLineType.WATER_SUBTOTAL,
                "BASE IMPONIBLE",
                null,
                null,
                null,
                null,
                waterTotals.base(),
                new TaxInfo(waterTotals.base(), null, null, waterTotals.base()),
                lines.size()));
        lines.add(line(
                InvoiceLineType.WATER_VAT,
                "IMPORTE IVA",
                null,
                null,
                null,
                null,
                waterTotals.vat(),
                new TaxInfo(null, null, waterTotals.vat(), null),
                lines.size()));
        lines.add(line(
                InvoiceLineType.WATER_TOTAL,
                "TOTAL FACTURA",
                null,
                null,
                null,
                null,
                waterTotals.total(),
                new TaxInfo(waterTotals.base(), null, waterTotals.vat(), waterTotals.total()),
                lines.size()));
        lines.add(line(
                InvoiceLineType.TOTAL_TO_PAY,
                "TOTAL A PAGAR",
                null,
                null,
                null,
                null,
                paymentTotal,
                new TaxInfo(null, null, null, paymentTotal),
                lines.size()));
        return lines;
    }

    private static List<InvoiceLine> buildWasteLines(Section wasteSection, Totals wasteTotals) {
        List<InvoiceLine> lines = new ArrayList<>();
        for (ConceptRow concept : wasteSection.concepts()) {
            TaxInfo tax = taxFor(concept);
            BigDecimal amount = concept.amount() != null ? concept.amount() : tax.base();
            if (amount == null) {
                throw new IllegalArgumentException("Missing waste amount");
            }
            lines.add(line(
                    InvoiceLineType.WASTE_COLLECTION,
                    conceptLabel(concept.label(), "BASURA"),
                    null,
                    null,
                    null,
                    null,
                    amount,
                    tax,
                    lines.size()));
        }
        BigDecimal wasteRate = ZERO.compareTo(wasteTotals.vat()) == 0 ? ZERO : null;
        lines.add(line(
                InvoiceLineType.WASTE_TOTAL,
                "TOTAL FACTURA",
                null,
                null,
                null,
                null,
                wasteTotals.total(),
                new TaxInfo(
                        wasteTotals.base(), wasteRate, wasteTotals.vat(), wasteTotals.total()),
                lines.size()));
        return lines;
    }

    private static InvoiceLine line(
            InvoiceLineType type,
            String concept,
            BigDecimal limitQuantity,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal amount,
            TaxInfo tax,
            int sortOrder) {
        return new InvoiceLine(
                null,
                null,
                type,
                concept,
                limitQuantity,
                quantity,
                unit,
                unitPrice,
                null,
                tax == null ? null : tax.base(),
                tax == null ? null : tax.rate(),
                tax == null ? null : tax.vat(),
                amount,
                tax == null ? null : tax.total(),
                null,
                sortOrder);
    }

    private static TaxInfo taxForBlock(Block block, BigDecimal rate) {
        if (block.amount() == null || rate == null) {
            return new TaxInfo(block.amount(), rate, null, null);
        }
        BigDecimal vat = computeVat(block.amount(), rate);
        return new TaxInfo(block.amount(), rate, vat, block.amount().add(vat));
    }

    private static TaxInfo taxFor(ConceptRow concept) {
        BigDecimal base = concept.taxBase();
        BigDecimal vat = concept.vatAmount();
        BigDecimal total = concept.totalAmount();
        if (base != null && vat != null && total != null) {
            if (base.add(vat).compareTo(total) != 0) {
                throw new TotalsMismatchException();
            }
            if (concept.amount() != null && base.compareTo(concept.amount()) == 0) {
                return new TaxInfo(base, concept.vatRate(), vat, total);
            }
        }
        if (concept.amount() != null && concept.vatRate() != null) {
            BigDecimal computedVat = computeVat(concept.amount(), concept.vatRate());
            return new TaxInfo(
                    concept.amount(), concept.vatRate(), computedVat,
                    concept.amount().add(computedVat));
        }
        if (base != null && vat != null && total != null) {
            return new TaxInfo(base, concept.vatRate(), vat, total);
        }
        BigDecimal fallbackBase = base != null ? base : concept.amount();
        BigDecimal fallbackTotal = total != null ? total : fallbackBase;
        return new TaxInfo(fallbackBase, concept.vatRate(), vat, fallbackTotal);
    }

    private static void validateSection(Section section) {
        if (section.concepts().isEmpty()) {
            throw new IllegalArgumentException("Missing concepts");
        }
        Totals totals = section.totals();
        if (totals.base() == null || totals.vat() == null || totals.total() == null) {
            throw new IllegalArgumentException("Incomplete totals");
        }
        if (totals.base().add(totals.vat()).compareTo(totals.total()) != 0) {
            throw new TotalsMismatchException();
        }
        BigDecimal baseSum = ZERO;
        BigDecimal vatSum = ZERO;
        BigDecimal totalSum = ZERO;
        for (ConceptRow concept : section.concepts()) {
            TaxInfo tax = taxFor(concept);
            if (tax.base() != null) {
                baseSum = baseSum.add(tax.base());
            }
            if (tax.vat() != null) {
                vatSum = vatSum.add(tax.vat());
            }
            if (tax.total() != null) {
                totalSum = totalSum.add(tax.total());
            }
        }
        if (baseSum.compareTo(totals.base()) != 0
                || vatSum.compareTo(totals.vat()) != 0
                || totalSum.compareTo(totals.total()) != 0) {
            throw new TotalsMismatchException();
        }
    }

    private static BigDecimal computeVat(BigDecimal base, BigDecimal rate) {
        return base.multiply(rate).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    private static ConceptRow findConcept(Section section, String plainLabel) {
        for (ConceptRow concept : section.concepts()) {
            if (concept.plainLabel().contains(plainLabel)) {
                return concept;
            }
        }
        return null;
    }

    private static String conceptLabel(String label, String fallback) {
        return label == null || label.isBlank() ? fallback : label;
    }

    private static List<Block> parseBlocks(List<Row> rows) {
        int headerIndex = -1;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (row.fragments().stream().anyMatch(f -> f.plain().equals("blq"))
                    && row.lowerText().contains("limite")) {
                headerIndex = i;
                break;
            }
        }
        if (headerIndex < 0) {
            return List.of();
        }
        Row header = rows.get(headerIndex);
        List<Double> groupStarts = header.fragments().stream()
                .filter(f -> f.plain().equals("blq"))
                .map(Fragment::x)
                .sorted()
                .toList();
        int endIndex = headerIndex + 1;
        while (endIndex < rows.size()
                && rows.get(endIndex).page() == header.page()
                && !rows.get(endIndex).lowerText().contains("conceptos facturados")) {
            endIndex++;
        }
        List<Block> blocks = new ArrayList<>();
        for (int i = headerIndex + 1; i < endIndex; i++) {
            Row row = rows.get(i);
            for (int g = 0; g < groupStarts.size(); g++) {
                double start = groupStarts.get(g) - 10.0;
                double end = g + 1 < groupStarts.size()
                        ? groupStarts.get(g + 1) - 5.0
                        : Double.MAX_VALUE;
                final double groupStart = start;
                final double groupEnd = end;
                List<Fragment> group = row.fragments().stream()
                        .filter(f -> f.x() >= groupStart && f.x() < groupEnd)
                        .sorted(Comparator.comparingDouble(Fragment::x))
                        .toList();
                List<String> tokens = groupTokens(group);
                if (tokens.size() < 5) {
                    continue;
                }
                Integer number = InvoicePdfTextSupport.parseInteger(tokens.get(0));
                BigDecimal limit = InvoicePdfTextSupport.parseDecimal(tokens.get(1));
                BigDecimal m3 = InvoicePdfTextSupport.parseDecimal(tokens.get(2));
                BigDecimal euroPerM3 = InvoicePdfTextSupport.parseDecimal(tokens.get(3));
                BigDecimal amount = InvoicePdfTextSupport.parseDecimal(tokens.get(4));
                if (number == null || limit == null || m3 == null || euroPerM3 == null
                        || amount == null) {
                    continue;
                }
                blocks.add(new Block(number, limit, m3, euroPerM3, amount));
            }
        }
        return blocks;
    }

    private static List<String> groupTokens(List<Fragment> group) {
        List<String> tokens = new ArrayList<>();
        for (Fragment fragment : group) {
            String text = fragment.original();
            if (text == null) {
                continue;
            }
            for (String token : text.trim().split("\\s+")) {
                if (!token.isEmpty()) {
                    tokens.add(token);
                }
            }
        }
        return tokens;
    }

    private static List<Integer> conceptHeaderIndexes(List<Row> rows) {
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            String lower = rows.get(i).lowerText();
            if (lower.contains("conceptos facturados") && lower.contains("base imponible")) {
                indexes.add(i);
            }
        }
        return indexes;
    }

    private static Section parseSection(List<Row> rows, int headerIndex) {
        Columns columns = parseColumns(rows, headerIndex);
        List<ConceptRow> concepts = new ArrayList<>();
        Totals totals = null;
        int headerPage = rows.get(headerIndex).page();
        for (int i = headerIndex + 1; i < rows.size(); i++) {
            Row row = rows.get(i);
            String lower = row.lowerText();
            if (lower.contains("conceptos facturados") && lower.contains("base imponible")) {
                break;
            }
            if (lower.contains("factura no") || lower.contains("total a pagar")) {
                break;
            }
            if (row.page() != headerPage) {
                break;
            }
            List<Fragment> labelFragments = row.fragments().stream()
                    .filter(f -> f.x() < columns.minX() - 25.0)
                    .toList();
            if (labelFragments.isEmpty()) {
                continue;
            }
            String label = joinFragments(labelFragments);
            if (label == null) {
                continue;
            }
            String plainLabel = InvoicePdfTextSupport.plainLower(label);
            Map<String, String> values = columns.values(row);
            if (plainLabel.equals("total factura")) {
                BigDecimal base = InvoicePdfTextSupport.parseDecimal(values.get("base"));
                BigDecimal vat = InvoicePdfTextSupport.parseDecimal(values.get("vat"));
                BigDecimal total = InvoicePdfTextSupport.parseDecimal(values.get("total"));
                if (base != null || vat != null || total != null) {
                    totals = new Totals(base, vat, total);
                }
                continue;
            }
            BigDecimal importe = InvoicePdfTextSupport.parseDecimal(values.get("importe"));
            BigDecimal m3Fac = InvoicePdfTextSupport.parseDecimal(values.get("m3Fac"));
            BigDecimal rate = parseRate(values.get("pct"), values.get("tipo"));
            BigDecimal base = InvoicePdfTextSupport.parseDecimal(values.get("base"));
            BigDecimal vat = InvoicePdfTextSupport.parseDecimal(values.get("vat"));
            BigDecimal total = InvoicePdfTextSupport.parseDecimal(values.get("total"));
            if (importe == null && base == null && total == null) {
                continue;
            }
            concepts.add(new ConceptRow(
                    label, plainLabel, m3Fac, importe, rate, base, vat, total));
        }
        if (totals == null) {
            throw new IllegalArgumentException("Missing section totals");
        }
        return new Section(concepts, totals);
    }

    private static String joinFragments(List<Fragment> fragments) {
        String joined = fragments.stream()
                .sorted(Comparator.comparingDouble(Fragment::x))
                .map(f -> InvoicePdfTextSupport.collapseSpaces(f.original()))
                .filter(text -> text != null && !text.isBlank())
                .reduce((a, b) -> a + " " + b)
                .orElse(null);
        return joined == null || joined.isBlank()
                ? null
                : InvoicePdfTextSupport.collapseSpaces(joined);
    }

    private static BigDecimal parseRate(String pct, String tipo) {
        if (containsExempt(pct) || containsExempt(tipo)) {
            return ZERO;
        }
        BigDecimal rate = InvoicePdfTextSupport.parseDecimal(pct);
        if (rate == null) {
            rate = InvoicePdfTextSupport.parseDecimal(tipo);
        }
        return rate;
    }

    private static boolean containsExempt(String value) {
        return value != null && InvoicePdfTextSupport.plainLower(value).contains("exento");
    }

    private static Columns parseColumns(List<Row> rows, int headerIndex) {
        Row header = rows.get(headerIndex);
        Columns columns = new Columns(
                columnX(header, f -> canonical(f).startsWith("m3")),
                columnX(header, f -> canonical(f).equals("importe")),
                columnX(header, f -> f.plain().startsWith("%")),
                columnX(header, f -> f.plain().startsWith("tipo")),
                columnX(header, f -> canonical(f).startsWith("baseimponible")),
                columnX(header, f -> canonical(f).startsWith("importeiva")),
                columnX(header, f -> canonical(f).startsWith("importetotal")));
        boolean baseLabel = headerContainsLabel(header, "baseimponible");
        boolean vatLabel = headerContainsLabel(header, "importeiva");
        boolean totalLabel = headerContainsLabel(header, "importetotal");
        boolean missingRight = (baseLabel && Double.isNaN(columns.base()))
                || (vatLabel && Double.isNaN(columns.vat()))
                || (totalLabel && Double.isNaN(columns.total()));
        if (missingRight) {
            // Algunos PDF fusionan rótulos de la zona derecha ("Base Imponible Importe I.V.A.
            // Importe Total") en un único fragmento; se reconstruyen sus columnas a partir de
            // los valores numéricos de las filas de datos de la sección.
            columns = reconstructRightColumns(
                    rows, headerIndex, columns, baseLabel, vatLabel, totalLabel);
        }
        if (Double.isNaN(columns.importe()) || Double.isNaN(columns.base())
                || Double.isNaN(columns.vat()) || Double.isNaN(columns.total())) {
            throw new IllegalArgumentException("Missing concept columns");
        }
        return columns;
    }

    private static String canonical(Fragment fragment) {
        return InvoicePdfTextSupport.canonical(fragment.original());
    }

    private static boolean headerContainsLabel(Row header, String canonicalLabel) {
        return header.fragments().stream()
                .map(AqualiaBillParser::canonical)
                .anyMatch(text -> text.contains(canonicalLabel));
    }

    private static Columns reconstructRightColumns(
            List<Row> rows,
            int headerIndex,
            Columns columns,
            boolean baseLabel,
            boolean vatLabel,
            boolean totalLabel) {
        double leftBoundary = maxFinite(
                columns.m3Fac(), columns.importe(), columns.pct(), columns.tipo());
        if (Double.isNaN(leftBoundary)) {
            return columns;
        }
        List<Double> candidates = new ArrayList<>();
        for (Row row : conceptDataRows(rows, headerIndex)) {
            for (Fragment fragment : row.fragments()) {
                if (fragment.x() > leftBoundary + COLUMN_MARGIN
                        && InvoicePdfTextSupport.parseDecimal(fragment.original()) != null) {
                    candidates.add(fragment.x());
                }
            }
        }
        List<Double> clusters = columnClusters(candidates);
        boolean[] used = new boolean[clusters.size()];
        double[] positions = {columns.base(), columns.vat(), columns.total()};
        boolean[] labels = {baseLabel, vatLabel, totalLabel};
        for (int i = 0; i < positions.length; i++) {
            if (!Double.isNaN(positions[i])) {
                int match = nearestCluster(clusters, used, positions[i]);
                if (match >= 0) {
                    used[match] = true;
                }
            }
        }
        for (int i = 0; i < positions.length; i++) {
            if (!Double.isNaN(positions[i]) || !labels[i]) {
                continue;
            }
            double lower = leftBoundary;
            for (int j = i - 1; j >= 0; j--) {
                if (!Double.isNaN(positions[j])) {
                    lower = positions[j];
                    break;
                }
            }
            double upper = Double.MAX_VALUE;
            for (int j = i + 1; j < positions.length; j++) {
                if (!Double.isNaN(positions[j])) {
                    upper = positions[j];
                    break;
                }
            }
            for (int c = 0; c < clusters.size(); c++) {
                double x = clusters.get(c);
                if (!used[c] && x > lower && x < upper) {
                    positions[i] = x;
                    used[c] = true;
                    break;
                }
            }
        }
        return new Columns(
                columns.m3Fac(),
                columns.importe(),
                columns.pct(),
                columns.tipo(),
                positions[0],
                positions[1],
                positions[2]);
    }

    private static List<Row> conceptDataRows(List<Row> rows, int headerIndex) {
        int page = rows.get(headerIndex).page();
        List<Row> dataRows = new ArrayList<>();
        for (int i = headerIndex + 1; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (row.page() != page) {
                break;
            }
            String lower = row.lowerText();
            if ((lower.contains("conceptos facturados") && lower.contains("base imponible"))
                    || lower.contains("factura no")
                    || lower.contains("total a pagar")) {
                break;
            }
            dataRows.add(row);
        }
        return dataRows;
    }

    private static List<Double> columnClusters(List<Double> candidates) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        List<Double> sorted = new ArrayList<>(candidates);
        sorted.sort(Double::compare);
        List<Double> clusters = new ArrayList<>();
        List<Double> current = new ArrayList<>();
        for (double x : sorted) {
            if (!current.isEmpty()
                    && x - current.get(current.size() - 1) > COLUMN_CLUSTER_GAP) {
                clusters.add(median(current));
                current = new ArrayList<>();
            }
            current.add(x);
        }
        clusters.add(median(current));
        return clusters;
    }

    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        sorted.sort(Double::compare);
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 1) {
            return sorted.get(middle);
        }
        return (sorted.get(middle - 1) + sorted.get(middle)) / 2.0;
    }

    private static int nearestCluster(List<Double> clusters, boolean[] used, double target) {
        int best = -1;
        double bestDistance = COLUMN_MATCH_TOLERANCE;
        for (int i = 0; i < clusters.size(); i++) {
            if (used[i]) {
                continue;
            }
            double distance = Math.abs(clusters.get(i) - target);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    private static double maxFinite(double... values) {
        double max = Double.NaN;
        for (double value : values) {
            if (!Double.isNaN(value) && (Double.isNaN(max) || value > max)) {
                max = value;
            }
        }
        return max;
    }

    private static double columnX(Row header, java.util.function.Predicate<Fragment> predicate) {
        return header.fragments().stream()
                .filter(predicate)
                .mapToDouble(Fragment::x)
                .min()
                .orElse(Double.NaN);
    }

    private static IssuerInfo parseIssuer(Fragment fragment) {
        String original = fragment.original().trim();
        Matcher matcher = CIF_PATTERN.matcher(original);
        if (!matcher.find()) {
            return null;
        }
        String taxId = matcher.group(1);
        String name = InvoicePdfTextSupport.collapseSpaces(
                stripTrailingPunctuation(original.substring(0, matcher.start())));
        if (name == null || name.isBlank()) {
            return null;
        }
        return new IssuerInfo(name, taxId, fragment);
    }

    private static String stripTrailingPunctuation(String value) {
        int end = value.length();
        while (end > 0) {
            char current = value.charAt(end - 1);
            if (current != ',' && current != ':' && current != ';') {
                break;
            }
            end--;
        }
        return value.substring(0, end);
    }

    private static List<NumberOccurrence> findInvoiceNumberOccurrences(List<Fragment> fragments) {
        List<NumberOccurrence> occurrences = new ArrayList<>();
        for (Fragment fragment : fragments) {
            Matcher matcher = INVOICE_NUMBER_PATTERN.matcher(fragment.original().trim());
            while (matcher.find()) {
                String number = matcher.group(1).trim();
                if (!number.isBlank()) {
                    occurrences.add(new NumberOccurrence(number, fragment));
                }
            }
        }
        return occurrences;
    }

    private static boolean nearerWater(
            Fragment fragment, IssuerInfo waterIssuer, IssuerInfo wasteIssuer) {
        return distance(fragment, waterIssuer.fragment())
                <= distance(fragment, wasteIssuer.fragment());
    }

    private static double distance(Fragment left, Fragment right) {
        if (left.page() != right.page()) {
            return Double.MAX_VALUE;
        }
        double dx = left.x() - right.x();
        double dy = left.y() - right.y();
        return dx * dx + dy * dy;
    }

    private static String extractContractNumber(List<Fragment> fragments) {
        for (Fragment fragment : fragments) {
            String plain = fragment.plain();
            if (plain.contains("contrato")) {
                Matcher matcher = CONTRACT_NUMBER_PATTERN.matcher(fragment.original().trim());
                if (matcher.find()) {
                    return InvoicePdfTextSupport.collapseSpaces(matcher.group(1));
                }
            }
        }
        return null;
    }

    private static BigDecimal extractTotalToPay(List<Fragment> fragments) {
        BigDecimal result = null;
        for (Fragment fragment : fragments) {
            if (!fragment.plain().contains("total a pagar")) {
                continue;
            }
            String after = InvoicePdfTextSupport.afterColon(fragment.original());
            BigDecimal value = InvoicePdfTextSupport.parseDecimal(after);
            if (value == null) {
                Optional<MoneyMatch> money =
                        InvoicePdfTextSupport.lastMoney(fragment.original());
                if (money.isPresent()) {
                    value = money.get().amount();
                }
            }
            if (value == null) {
                continue;
            }
            if (result != null && result.compareTo(value) != 0) {
                throw new TotalsMismatchException();
            }
            result = value;
        }
        return result;
    }

    private static ReadingRow readingRow(List<Row> rows, String label) {
        for (Row row : rows) {
            Fragment labelFragment = findRowLabel(row, label);
            if (labelFragment == null) {
                continue;
            }
            BigDecimal reading = InvoicePdfTextSupport.parseDecimal(
                    valueForLabelInRow(row, labelFragment));
            LocalDate date = null;
            Fragment dateLabel = findRowLabel(row, "fecha");
            if (dateLabel != null) {
                date = InvoicePdfTextSupport.parseDate(valueForLabelInRow(row, dateLabel));
            }
            return new ReadingRow(reading, date);
        }
        return new ReadingRow(null, null);
    }

    private static String rowValue(List<Row> rows, String rowLabel, String valueLabel) {
        for (Row row : rows) {
            Fragment labelFragment = findRowLabel(row, rowLabel);
            if (labelFragment == null) {
                continue;
            }
            if (valueLabel == null) {
                return valueForLabelInRow(row, labelFragment);
            }
            Fragment valueFragment = findRowLabel(row, valueLabel);
            if (valueFragment == null) {
                return null;
            }
            return valueForLabelInRow(row, valueFragment);
        }
        return null;
    }

    private static Fragment findRowLabel(Row row, String label) {
        for (Fragment fragment : row.fragments()) {
            String plain = fragment.plain();
            if (plain.equals(label) || plain.startsWith(label + ":")) {
                return fragment;
            }
        }
        return null;
    }

    private static String valueForLabelInRow(Row row, Fragment labelFragment) {
        String after = InvoicePdfTextSupport.afterColon(labelFragment.original());
        if (after != null) {
            return after;
        }
        return row.fragments().stream()
                .filter(f -> f.x() > labelFragment.x() + 0.5)
                .min(Comparator.comparingDouble(Fragment::x))
                .map(Fragment::original)
                .map(InvoicePdfTextSupport::collapseSpaces)
                .orElse(null);
    }

    private static String labelValue(List<Fragment> fragments, String label) {
        Fragment labelFragment = findLabelFragment(fragments, label);
        if (labelFragment == null) {
            return null;
        }
        String after = InvoicePdfTextSupport.afterColon(labelFragment.original());
        if (after != null) {
            return InvoicePdfTextSupport.collapseSpaces(after);
        }
        String remainder = remainderAfterLabelTokens(labelFragment, label);
        if (remainder != null) {
            return InvoicePdfTextSupport.collapseSpaces(remainder);
        }
        Fragment right = rightFragment(fragments, labelFragment);
        if (right != null) {
            return InvoicePdfTextSupport.collapseSpaces(right.original());
        }
        return belowFragment(fragments, labelFragment)
                .map(Fragment::original)
                .map(InvoicePdfTextSupport::collapseSpaces)
                .orElse(null);
    }

    private static Fragment findLabelFragment(List<Fragment> fragments, String label) {
        for (Fragment fragment : fragments) {
            String plain = fragment.plain();
            if (plain.equals(label) || plain.startsWith(label + ":")) {
                return fragment;
            }
        }
        for (Fragment fragment : fragments) {
            if (fragment.plain().startsWith(label + " ")) {
                return fragment;
            }
        }
        return null;
    }

    private static String remainderAfterLabelTokens(Fragment fragment, String label) {
        if (!fragment.plain().startsWith(label + " ")) {
            return null;
        }
        int tokens = label.trim().split("\\s+").length;
        String original = fragment.original().trim();
        int index = 0;
        for (int token = 0; token < tokens; token++) {
            while (index < original.length() && Character.isWhitespace(original.charAt(index))) {
                index++;
            }
            while (index < original.length() && !Character.isWhitespace(original.charAt(index))) {
                index++;
            }
        }
        if (index >= original.length()) {
            return null;
        }
        return original.substring(index).trim();
    }

    private static Fragment rightFragment(List<Fragment> fragments, Fragment labelFragment) {
        return fragments.stream()
                .filter(f -> f.page() == labelFragment.page())
                .filter(f -> Math.abs(f.y() - labelFragment.y())
                        <= InvoicePdfTextSupport.ROW_TOLERANCE)
                .filter(f -> f.x() > labelFragment.x() + 0.5)
                .min(Comparator.comparingDouble(Fragment::x))
                .orElse(null);
    }

    private static Optional<Fragment> belowFragment(
            List<Fragment> fragments, Fragment labelFragment) {
        return fragments.stream()
                .filter(f -> f.page() == labelFragment.page())
                .filter(f -> f.y() > labelFragment.y() + 1.0)
                .filter(f -> f.y() - labelFragment.y() <= InvoicePdfTextSupport.BLOCK_MAX_DISTANCE)
                .filter(f -> Math.abs(f.x() - labelFragment.x())
                        <= InvoicePdfTextSupport.COLUMN_TOLERANCE)
                .min(Comparator.comparingDouble(Fragment::y)
                        .thenComparingDouble(Fragment::x));
    }

    private static Integer extractUsers(List<Fragment> fragments) {
        for (Fragment fragment : fragments) {
            Matcher matcher = USERS_IN_FRAGMENT_PATTERN.matcher(fragment.plain());
            if (matcher.find()) {
                return Integer.valueOf(matcher.group(1));
            }
        }
        return null;
    }

    private static UsersSuffix matchUsersSuffix(String value) {
        Matcher matcher = USERS_SUFFIX_PATTERN.matcher(value);
        if (matcher.find()) {
            return new UsersSuffix(
                    InvoicePdfTextSupport.collapseSpaces(value.substring(0, matcher.start())),
                    matcher.group(1));
        }
        return null;
    }

    private static String required(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required field");
        }
        return value;
    }

    private record UsersSuffix(String activity, String users) {
    }

    private record IssuerInfo(String name, String taxId, Fragment fragment) {
    }

    private record NumberOccurrence(String number, Fragment fragment) {
    }

    private record Block(
            int number, BigDecimal limit, BigDecimal m3, BigDecimal euroPerM3, BigDecimal amount) {
    }

    private record ReadingRow(BigDecimal reading, LocalDate date) {
    }

    private record ConceptRow(
            String label,
            String plainLabel,
            BigDecimal m3Fac,
            BigDecimal amount,
            BigDecimal vatRate,
            BigDecimal taxBase,
            BigDecimal vatAmount,
            BigDecimal totalAmount) {
    }

    private record Totals(BigDecimal base, BigDecimal vat, BigDecimal total) {
    }

    private record TaxInfo(BigDecimal base, BigDecimal rate, BigDecimal vat, BigDecimal total) {
    }

    private record Section(List<ConceptRow> concepts, Totals totals) {
    }

    private record Columns(
            double m3Fac, double importe, double pct, double tipo, double base, double vat,
            double total) {

        double minX() {
            double min = Double.MAX_VALUE;
            for (double value : new double[] {m3Fac, importe, pct, tipo, base, vat, total}) {
                if (!Double.isNaN(value) && value < min) {
                    min = value;
                }
            }
            return min;
        }

        Map<String, String> values(Row row) {
            Map<String, String> result = new java.util.LinkedHashMap<>();
            for (Fragment fragment : row.fragments()) {
                if (fragment.x() < minX() - 25.0) {
                    continue;
                }
                String column = nearest(fragment.x());
                if (column != null) {
                    result.putIfAbsent(
                            column, InvoicePdfTextSupport.collapseSpaces(fragment.original()));
                }
            }
            return result;
        }

        private String nearest(double x) {
            String bestName = null;
            double bestDistance = Double.MAX_VALUE;
            String[] names = {"m3Fac", "importe", "pct", "tipo", "base", "vat", "total"};
            double[] positions = {m3Fac, importe, pct, tipo, base, vat, total};
            for (int i = 0; i < names.length; i++) {
                if (Double.isNaN(positions[i])) {
                    continue;
                }
                double distance = Math.abs(x - positions[i]);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestName = names[i];
                }
            }
            return bestName;
        }
    }

    private static final class TotalsMismatchException extends RuntimeException {
    }
}
