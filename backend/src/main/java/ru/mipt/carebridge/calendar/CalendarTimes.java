package ru.mipt.carebridge.calendar;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Время «ЧЧ:ММ» и период «с … по … включительно» в поясе подопечного — как в контракте */
public final class CalendarTimes {
    public static final String HH_MM = "^([01][0-9]|2[0-3]):[0-5][0-9]$";
    /** Самый длинный период — месяц с соседними неделями */
    public static final int MAX_PERIOD_DAYS = 42;

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private CalendarTimes() {
    }

    public static LocalTime parse(String value) {
        return value == null ? null : LocalTime.parse(value, FORMAT);
    }

    public static String format(LocalTime value) {
        return value == null ? null : value.format(FORMAT);
    }

    public static String local(Instant value, ZoneId zone) {
        return format(value.atZone(zone).toLocalTime());
    }

    /** Начало первого дня и начало дня после последнего; иначе 400 */
    public static Instant[] period(LocalDate from, LocalDate to, ZoneId zone) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) + 1 > MAX_PERIOD_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Период — от 1 до " + MAX_PERIOD_DAYS + " дней, to не раньше from");
        }
        return new Instant[]{
                from.atStartOfDay(zone).toInstant(),
                to.plusDays(1).atStartOfDay(zone).toInstant()
        };
    }
}
