package com.baltdh.dailyoffice;

import java.text.SimpleDateFormat;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EntryDate {
    private static final String[] MONTHS = {"Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"};
    private static final Pattern DAY_FIRST = Pattern.compile("(\\d{2})[./-](\\d{2})[./-](\\d{4}|\\d{2})");
    private static final Pattern YEAR_FIRST = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");

    private static final ThreadLocal<SimpleDateFormat> FORMAT = new ThreadLocal<SimpleDateFormat>() {
        @Override protected SimpleDateFormat initialValue() {
            return new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("pt", "BR"));
        }
    };

    private EntryDate() {}

    public static String format(long epochMillis) {
        return FORMAT.get().format(new Date(epochMillis));
    }

    public static String formatOrUnknown(long epochMillis) {
        return epochMillis <= 0 ? "Data não registrada (lançamento antigo)" : format(epochMillis);
    }

    /** Data efetiva: a informada no lançamento ou, em registros antigos, a do cadastro. Pode ser null. */
    public static LocalDate effective(String isoDate, long createdAt) {
        if (isoDate != null && !isoDate.isEmpty()) {
            try { return LocalDate.parse(isoDate); }
            catch (DateTimeException ignored) { /* usa a data do cadastro */ }
        }
        return createdAt <= 0 ? null
                : Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public static String formatDay(LocalDate date) {
        return String.format(Locale.ROOT, "%02d/%02d/%04d",
                date.getDayOfMonth(), date.getMonthValue(), date.getYear());
    }

    public static String monthName(int month) { return MONTHS[month - 1]; }

    public static String monthTitle(LocalDate date) {
        return date == null ? "Sem data" : monthName(date.getMonthValue()) + " de " + date.getYear();
    }

    /** Lê datas de comprovantes (dd/MM/aaaa, dd/MM/aa ou aaaa-MM-dd); null quando a data não existe. */
    public static LocalDate parseReceipt(String value) {
        if (value == null) return null;
        try {
            Matcher iso = YEAR_FIRST.matcher(value.trim());
            if (iso.matches()) {
                return LocalDate.of(Integer.parseInt(iso.group(1)),
                        Integer.parseInt(iso.group(2)), Integer.parseInt(iso.group(3)));
            }
            Matcher day = DAY_FIRST.matcher(value.trim());
            if (!day.matches()) return null;
            int year = Integer.parseInt(day.group(3));
            return LocalDate.of(year < 100 ? 2000 + year : year,
                    Integer.parseInt(day.group(2)), Integer.parseInt(day.group(1)));
        } catch (DateTimeException ex) {
            return null;
        }
    }
}
