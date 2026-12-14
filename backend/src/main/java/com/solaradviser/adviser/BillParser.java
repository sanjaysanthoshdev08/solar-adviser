package com.solaradviser.adviser;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the bill numbers in the text of a bill (from a PDF or from OCR of a photo).
 *
 * These are general rules that fit most Indian electricity bills (KSEB included): they look for labels such as
 * "Units Consumed", "Net Payable", "Connected Load" and the number next to them. When a value is not found it
 * stays null, and the customer types it on the check step. Loose guesses (any number next to "Rs" or "units") are
 * left out on purpose: an empty box is better than a wrong number the customer might not notice. Tune these rules with real KSEB bills.
 */
public final class BillParser {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE;

    // A money or plain number, e.g. 1,234.50 or 1234 or 1234.5
    private static final String NUMBER = "(\\d{1,3}(?:,\\d{2,3})+(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?)";
    // A date like 12/03/2026, 12-03-26, 12.03.2026 or 12-Mar-2026
    private static final String DATE = "(\\d{1,2}[-/.](?:\\d{1,2}|[A-Za-z]{3})[-/.]\\d{2,4})";

    private static final List<Pattern> UNITS = List.of(
            Pattern.compile("(?:units?\\s*consumed|total\\s*consumption|consumption\\s*\\(?\\s*(?:units|kwh)\\s*\\)?"
                    + "|total\\s*units|energy\\s*consumed|units\\s*billed)[^0-9\\n]{0,25}" + NUMBER, FLAGS),
            Pattern.compile("consumption[^0-9\\n]{0,20}" + NUMBER, FLAGS));

    private static final Pattern PREVIOUS_READING = Pattern.compile(
            "(?:previous|prev\\.?|last|old)\\s*(?:meter\\s*)?reading[^0-9\\n]{0,25}(?:" + DATE + "[^0-9\\n]{0,10})?(\\d{1,7})(?![-/.]\\d)", FLAGS);
    private static final Pattern PRESENT_READING = Pattern.compile(
            "(?:present|current|new)\\s*(?:meter\\s*)?reading[^0-9\\n]{0,25}(?:" + DATE + "[^0-9\\n]{0,10})?(\\d{1,7})(?![-/.]\\d)", FLAGS);

    private static final List<Pattern> AMOUNT = List.of(
            Pattern.compile("(?:net\\s*(?:amount\\s*)?payable|total\\s*(?:amount\\s*)?payable|amount\\s*payable"
                    + "|payable\\s*amount|net\\s*amount|amount\\s*due|total\\s*amount|bill\\s*amount|total\\s*bill(?:\\s*amount)?)"
                    + "[^0-9\\n]{0,25}" + NUMBER, FLAGS));

    private static final List<Pattern> PERIOD = List.of(
            Pattern.compile("(?:bill(?:ing)?|reading|consumption)\\s*period[^0-9\\n]{0,20}" + DATE
                    + "[^0-9\\n]{0,10}" + DATE, FLAGS),
            Pattern.compile("from[^0-9\\n]{0,10}" + DATE + "[^0-9\\n]{0,10}to[^0-9\\n]{0,10}" + DATE, FLAGS),
            Pattern.compile("(?:previous|prev\\.?)\\s*reading\\s*date[^0-9\\n]{0,15}" + DATE
                    + "[\\s\\S]{0,80}?(?:present|current)\\s*reading\\s*date[^0-9\\n]{0,15}" + DATE, FLAGS));

    private static final Pattern DAYS = Pattern.compile(
            "(?:no\\.?\\s*of\\s*days|billing\\s*days|bill\\s*days|number\\s*of\\s*days|days\\s*billed)[^0-9\\n]{0,10}(\\d{1,3})", FLAGS);

    private static final Pattern CONNECTED_LOAD = Pattern.compile(
            "(?:connected|sanctioned|contract(?:ed)?)\\s*load[^0-9\\n]{0,15}(\\d+(?:\\.\\d+)?)\\s*(kw|kva|w|watts?)?", FLAGS);

    private static final Pattern PHASE = Pattern.compile(
            "\\b(single|three|1|3)\\s*-?\\s*(?:phase|ph)\\b|\\bphase\\s*[:\\-]?\\s*(single|three|1|3)\\b", FLAGS);

    private static final Pattern TARIFF = Pattern.compile(
            "\\b(LT|HT)\\s*[-\\s]?\\s*([0-9]{1,2}|I{1,3}|IV|VI{0,3}|V)\\s*[-\\s]?\\s*\\(?\\s*([A-G])?\\s*\\)?(?=[^A-Za-z0-9]|$)", FLAGS);

    private static final Map<String, Integer> MONTHS = Map.ofEntries(
            Map.entry("jan", 1), Map.entry("feb", 2), Map.entry("mar", 3), Map.entry("apr", 4),
            Map.entry("may", 5), Map.entry("jun", 6), Map.entry("jul", 7), Map.entry("aug", 8),
            Map.entry("sep", 9), Map.entry("oct", 10), Map.entry("nov", 11), Map.entry("dec", 12));

    private BillParser() {
    }

    /** The values found, plus a list of what was found (shown to the customer). */
    public record Result(BillFields fields, List<String> found) {}

    public static Result parse(String rawText) {
        String text = rawText == null ? "" : rawText.replace('\r', '\n').replace(' ', ' ');
        List<String> found = new ArrayList<>();

        // Bill period
        LocalDate from = null;
        LocalDate to = null;
        for (Pattern p : PERIOD) {
            Matcher m = p.matcher(text);
            if (m.find()) {
                LocalDate a = parseDate(m.group(1));
                LocalDate b = parseDate(m.group(2));
                if (a != null && b != null && b.isAfter(a) && ChronoUnit.DAYS.between(a, b) <= 120) {
                    from = a;
                    to = b;
                    found.add("bill period");
                    break;
                }
            }
        }

        Integer days = null;
        Matcher dm = DAYS.matcher(text);
        while (dm.find()) {
            int d = Integer.parseInt(dm.group(1));
            if (d >= 7 && d <= 120) {
                days = d;
                break;
            }
        }
        if (days == null && from != null) {
            days = (int) ChronoUnit.DAYS.between(from, to);
        }
        if (days != null) {
            found.add("days");
        }

        // Units: a labelled value first, then present - previous meter reading
        Integer units = firstNumber(UNITS, text, 1, 20000);
        if (units == null) {
            Integer prev = lastGroupNumber(PREVIOUS_READING, text);
            Integer now = lastGroupNumber(PRESENT_READING, text);
            if (prev != null && now != null && now > prev && now - prev <= 20000) {
                units = now - prev;
            }
        }
        if (units != null) {
            found.add("units");
        }

        Double amount = null;
        for (Pattern p : AMOUNT) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                Double v = toDouble(m.group(1));
                if (v != null && v >= 1 && v <= 1_000_000) {
                    amount = v;
                    break;
                }
            }
            if (amount != null) {
                found.add("amount");
                break;
            }
        }

        Double connectedLoadKw = null;
        Matcher cm = CONNECTED_LOAD.matcher(text);
        if (cm.find()) {
            double value = Double.parseDouble(cm.group(1));
            String unit = cm.group(2) == null ? "" : cm.group(2).toLowerCase(Locale.ROOT);
            // Written in watts ("W", or a large number without a unit)
            if (unit.startsWith("w") || (unit.isEmpty() && value > 100)) {
                value = value / 1000.0;
            }
            if (value > 0 && value <= 100) {
                connectedLoadKw = Math.round(value * 100) / 100.0;
                found.add("connected load");
            }
        }

        Integer phase = null;
        Matcher pm = PHASE.matcher(text);
        if (pm.find()) {
            String v = (pm.group(1) != null ? pm.group(1) : pm.group(2)).toLowerCase(Locale.ROOT);
            phase = v.equals("single") || v.equals("1") ? 1 : 3;
            found.add("phase");
        }

        String tariff = null;
        Matcher tm = TARIFF.matcher(text);
        if (tm.find()) {
            tariff = (tm.group(1) + "-" + tm.group(2) + (tm.group(3) == null ? "" : tm.group(3)))
                    .toUpperCase(Locale.ROOT);
            found.add("tariff");
        }

        return new Result(new BillFields(units, days, amount, from, to, connectedLoadKw, phase, tariff), found);
    }

    private static Integer firstNumber(List<Pattern> patterns, String text, int min, int max) {
        for (Pattern p : patterns) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                Double v = toDouble(m.group(1));
                if (v != null && v >= min && v <= max) {
                    return (int) Math.round(v);
                }
            }
        }
        return null;
    }

    private static Integer lastGroupNumber(Pattern p, String text) {
        Matcher m = p.matcher(text);
        if (m.find()) {
            String g = m.group(m.groupCount());
            try {
                return Integer.parseInt(g);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static Double toDouble(String s) {
        try {
            return Double.parseDouble(s.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Day first (Indian format): 12/03/2026, 12-03-26, 12.03.2026, 12-Mar-2026. */
    static LocalDate parseDate(String s) {
        String[] parts = s.split("[-/.]");
        if (parts.length != 3) {
            return null;
        }
        try {
            int day = Integer.parseInt(parts[0]);
            Integer month = parts[1].matches("\\d+")
                    ? Integer.valueOf(parts[1])
                    : MONTHS.get(parts[1].toLowerCase(Locale.ROOT));
            int year = Integer.parseInt(parts[2]);
            if (year < 100) {
                year += 2000;
            }
            if (month == null || year < 2000 || year > 2100) {
                return null;
            }
            return LocalDate.of(year, month, day);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
