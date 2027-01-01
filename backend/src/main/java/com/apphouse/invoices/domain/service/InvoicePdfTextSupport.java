package com.apphouse.invoices.domain.service;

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
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Helpers compartidos por los parsers de facturas PDF: normalización tolerante de texto,
 * agrupación de fragmentos por posición, parseo de números y fechas españolas. Java puro, sin
 * PDFBox ni Spring.
 */
public final class InvoicePdfTextSupport {

    public static final double ROW_TOLERANCE = 4.0;
    public static final double COLUMN_TOLERANCE = 50.0;
    public static final double BLOCK_MAX_GAP = 16.0;
    public static final double BLOCK_MAX_DISTANCE = 120.0;

    public static final Pattern MONEY_IN_TEXT = Pattern.compile(
            "(-?\\s*\\d{1,3}(?:\\.\\d{3})*,\\d{1,2}|-?\\s*\\d+,\\d{1,2})\\s*(?:€|EUR\\b)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    public static final Pattern MONEY_FRAGMENT = Pattern.compile(
            "^-?\\s*\\d{1,3}(?:\\.\\d{3})*,\\d{1,2}\\s*(?:€|EUR)?$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    public static final Pattern NUMBER = Pattern.compile("-?\\d+(?:[.,]\\d+)?");
    public static final Pattern QUANTITY_UNIT = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(kWh|kW|meses|mes|días|dias|día|dia)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
                    | Pattern.UNICODE_CHARACTER_CLASS);
    public static final Pattern UNIT_PRICE = Pattern.compile(
            "(\\d{1,3}(?:\\.\\d{3})*,\\d+|\\d+,\\d+)\\s*€\\s*/");
    public static final Pattern PERCENT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*%");
    public static final Pattern DATE_IN_TEXT = Pattern.compile("\\d{1,2}/\\d{1,2}/\\d{4}");

    private static final DateTimeFormatter SLASH_DATE = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d/M/yyyy")
            .toFormatter(Locale.ROOT);
    private static final DateTimeFormatter SPANISH_LONG_DATE = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d 'de' MMMM 'de' yyyy")
            .toFormatter(Locale.forLanguageTag("es-ES"));

    private InvoicePdfTextSupport() {
    }

    public static List<Fragment> toFragments(List<PdfTextLine> lines) {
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

    public static List<Row> toRows(List<Fragment> fragments) {
        if (fragments == null) {
            return List.of();
        }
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

    public static String extractBlockBelow(
            List<Fragment> fragments,
            String label,
            boolean singleLine,
            Predicate<String> knownLabel) {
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
            if (knownLabel.test(candidate.plain())) {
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

    public static String extractValueAfterLabel(List<Fragment> fragments, String label) {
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

    public static Fragment findLabel(List<Fragment> fragments, String label) {
        for (Fragment fragment : fragments) {
            String plain = fragment.plain();
            if (plain.equals(label) || plain.startsWith(label + ":")
                    || plain.startsWith(label + " ")) {
                return fragment;
            }
        }
        return null;
    }

    public static Optional<MoneyMatch> lastMoney(String text) {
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

    public static Integer parseInteger(String value) {
        if (value == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("\\d+").matcher(value);
        return matcher.find() ? Integer.valueOf(matcher.group()) : null;
    }

    public static BigDecimal parseDecimal(String raw) {
        if (raw == null) {
            return null;
        }
        String cleaned = raw.replace("€", "")
                .replace("%", "")
                .replace("EUR", "")
                .replace("eur", "")
                .replace("\u00A0", "")
                .replace(" ", "")
                .replace("kWh", "")
                .replace("kW", "")
                .replace("m³", "")
                .replace("m3", "")
                .replace("M3", "")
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

    public static LocalDate parseDate(String raw) {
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

    public static List<LocalDate> extractDates(String raw) {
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

    public static String afterColon(String text) {
        int colon = text.indexOf(':');
        if (colon < 0 || colon == text.length() - 1) {
            return null;
        }
        String value = text.substring(colon + 1).trim();
        return value.isEmpty() ? null : value;
    }

    public static String plainLower(String value) {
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

    public static String canonical(String value) {
        return plainLower(value).replaceAll("[^a-z0-9]", "");
    }

    public static String collapseSpaces(String value) {
        if (value == null) {
            return null;
        }
        String collapsed = value.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
        return collapsed.isEmpty() ? null : collapsed;
    }

    public record Fragment(int page, double x, double y, String original, String plain) {
    }

    public record Row(
            int page, double y, List<Fragment> fragments, String text, String lowerText) {
    }

    public record MoneyMatch(BigDecimal amount, int start) {
    }
}
