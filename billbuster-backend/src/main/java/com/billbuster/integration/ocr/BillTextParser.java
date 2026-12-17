package com.billbuster.integration.ocr;

import com.billbuster.integration.BillExtractor.ExtractedBill;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MEMBER 3 (OCR): turns the text of a bill into fields.
 *
 * The text comes from Tesseract (photos / scanned PDFs) or straight from a digital PDF.
 * Each field is found with regular expressions that look for the label printed on Indian
 * electricity (BESCOM style) and water (BWSSB style) bills, followed by a value.
 * Anything not found is left null so the user can fill it in on the review screen.
 *
 * Plain Java with no libraries, so it can be tested on its own (see BillTextParserTest).
 */
public final class BillTextParser {

    private BillTextParser() {}

    // A number such as 1,234.50 or 168 (Indian grouping like 1,23,456.00 also works).
    private static final String NUM = "([0-9][0-9,]*(?:\\.[0-9]{1,2})?)";
    // Gap between a label and its value: spaces, colon, dash, currency, "(kWh)" style units, line break.
    private static final String GAP = "[\\s:=\\-–|]*(?:\\((?:kwh|kl|units?|rs\\.?|inr|₹)\\))?[\\s:=\\-–|]*(?:rs\\.?|inr|₹)?\\s*";

    private static final Pattern AMOUNT = Pattern.compile(
            "(?:net\\s+amount\\s+payable|total\\s+amount\\s+payable|amount\\s+payable|net\\s+payable|"
            + "total\\s+amount\\s+due|total\\s+due|amount\\s+due|net\\s+amount|bill\\s+amount|total\\s+amount|"
            + "payable\\s+amount|grand\\s+total)" + GAP + NUM,
            Pattern.CASE_INSENSITIVE);

    private static final Pattern UNITS_LABEL = Pattern.compile(
            "(?:units\\s+consumed|consumed\\s+units|total\\s+units|units\\s+billed|consumption|net\\s+units|units)"
            + GAP + NUM, Pattern.CASE_INSENSITIVE);

    private static final Pattern UNITS_SUFFIX = Pattern.compile(
            NUM + "\\s*(?:kwh|kilolit(?:re|er)s?|kl)\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern PREV = Pattern.compile(
            "(?:previous|prev\\.?|old|last)\\s+(?:meter\\s+)?reading" + GAP + NUM, Pattern.CASE_INSENSITIVE);
    private static final Pattern CURR = Pattern.compile(
            "(?:present|current|curr\\.?|new)\\s+(?:meter\\s+)?reading" + GAP + NUM, Pattern.CASE_INSENSITIVE);

    private static final String DATE = "(\\d{1,2}[/.\\-]\\d{1,2}[/.\\-]\\d{2,4}|\\d{1,2}[\\s\\-]?[A-Za-z]{3,9}[\\s\\-,]*\\d{2,4})";
    private static final Pattern DUE = Pattern.compile(
            "(?:due\\s+date|pay\\s+by|last\\s+date(?:\\s+for\\s+payment)?|payment\\s+due)" + "[\\s:=\\-–|]*" + DATE,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BILL_DATE = Pattern.compile(
            "(?:bill\\s+date|billing\\s+date|date\\s+of\\s+bill|bill\\s+issue\\s+date|reading\\s+date)" + "[\\s:=\\-–|]*" + DATE,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BILL_MONTH = Pattern.compile(
            "(?:bill(?:ing)?\\s+(?:month|period)|month)" + "[\\s:=\\-–|]*([A-Za-z]{3,9})[\\s\\-',]*(\\d{2,4})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CONSUMER = Pattern.compile(
            "(?:consumer\\s*(?:no|number|id)|account\\s*(?:no|number|id)|rr\\s*no|connection\\s*(?:no|id)|ca\\s*no)"
            + "\\.?[\\s:=\\-–|#]*([A-Za-z0-9/\\-]{4,20})",
            Pattern.CASE_INSENSITIVE);

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            pattern("d/M/uuuu"), pattern("d-M-uuuu"), pattern("d.M.uuuu"),
            pattern("d/M/uu"), pattern("d-M-uu"), pattern("d.M.uu"),
            pattern("d-MMM-uuuu"), pattern("d MMM uuuu"), pattern("dMMMuuuu"), pattern("d MMM, uuuu"),
            pattern("d-MMMM-uuuu"), pattern("d MMMM uuuu"), pattern("d-MMM-uu"));

    private static DateTimeFormatter pattern(String p) {
        return new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(p)
                .toFormatter(Locale.ENGLISH);
    }

    public static ExtractedBill parse(String rawText) {
        if (rawText == null || rawText.isBlank()) return ExtractedBill.empty();
        // Non-breaking spaces and runs of spaces/tabs become one space.
        String text = rawText.replace('\u00a0', ' ').replaceAll("[ \\t]+", " ");

        Double prev = number(PREV, text);
        Double curr = number(CURR, text);
        Double units = number(UNITS_LABEL, text);
        if (units == null) units = number(UNITS_SUFFIX, text);
        if (units == null && prev != null && curr != null && curr >= prev) units = curr - prev;

        LocalDate billDate = date(BILL_DATE, text);
        LocalDate month = monthOf(text);
        if (month == null && billDate != null) month = billDate.withDayOfMonth(1);

        return new ExtractedBill(
                month,
                units,
                number(AMOUNT, text),
                prev,
                curr,
                date(DUE, text),
                consumer(text));
    }

    /** First match of the pattern, as a number with commas removed. */
    static Double number(Pattern p, String text) {
        Matcher m = p.matcher(text);
        while (m.find()) {
            try {
                double v = Double.parseDouble(m.group(1).replace(",", ""));
                if (v >= 0) return v;
            } catch (NumberFormatException ignored) {
                // try the next match
            }
        }
        return null;
    }

    static LocalDate date(Pattern p, String text) {
        Matcher m = p.matcher(text);
        while (m.find()) {
            LocalDate d = parseDate(m.group(1));
            if (d != null) return d;
        }
        return null;
    }

    static LocalDate parseDate(String s) {
        String v = s.trim().replaceAll("\\s+", " ").replaceAll(",$", "");
        for (DateTimeFormatter f : DATE_FORMATS) {
            try {
                LocalDate d = LocalDate.parse(v, f);
                if (d.getYear() >= 2000 && d.getYear() <= 2100) return d;
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        return null;
    }

    private static LocalDate monthOf(String text) {
        Matcher m = BILL_MONTH.matcher(text);
        while (m.find()) {
            String monthName = m.group(1);
            String year = m.group(2);
            if (year.length() == 2) year = "20" + year;
            for (String fmt : new String[] {"MMM uuuu", "MMMM uuuu"}) {
                try {
                    String name = monthName.substring(0, 1).toUpperCase(Locale.ENGLISH) + monthName.substring(1).toLowerCase(Locale.ENGLISH);
                    return YearMonth.parse(name + " " + year, DateTimeFormatter.ofPattern(fmt, Locale.ENGLISH)).atDay(1);
                } catch (DateTimeParseException ignored) {
                    // try the long month name
                }
            }
        }
        return null;
    }

    private static String consumer(String text) {
        Matcher m = CONSUMER.matcher(text);
        while (m.find()) {
            String v = m.group(1);
            if (v.chars().anyMatch(Character::isDigit)) return v;
        }
        return null;
    }
}
