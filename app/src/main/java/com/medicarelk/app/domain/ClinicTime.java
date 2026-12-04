package com.medicarelk.app.domain;

import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class ClinicTime {
    public static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    public static final int WINDOW_DAYS = 60;
    public static final String IN_PERSON = "In-person";
    public static final String ONLINE = "Online";
    private static final Locale EN = Locale.ENGLISH;
    private ClinicTime() {}

    public static LocalDate today() { return LocalDate.now(ZONE); }
    public static long now() { return Instant.now().toEpochMilli(); }
    public static long millis(LocalDate date) { return date.atStartOfDay(ZONE).toInstant().toEpochMilli(); }
    public static ZonedDateTime at(long millis) { return Instant.ofEpochMilli(millis).atZone(ZONE); }
    public static String date(long millis) { return fullDate(at(millis).toLocalDate()); }
    public static String fullDate(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", EN));
    }
    public static String time(long millis) { return at(millis).format(DateTimeFormatter.ofPattern("h:mm a", EN)); }
    public static LocalDate gridStart(YearMonth month) {
        LocalDate first = month.atDay(1);
        return first.minusDays(first.getDayOfWeek().getValue() - 1L);
    }
    public static String price(int cents) {
        return "LKR " + NumberFormat.getIntegerInstance(EN).format(cents / 100)
                + (cents % 100 == 0 ? "" : String.format(EN, ".%02d", cents % 100));
    }
}
