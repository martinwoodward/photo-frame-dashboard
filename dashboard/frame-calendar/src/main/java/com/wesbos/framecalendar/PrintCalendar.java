package com.wesbos.framecalendar;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class PrintCalendar {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.UK);
    private static final Comparator<Event> PRINT_ORDER = Comparator
            .comparing((Event event) -> !event.allDay)
            .thenComparing(PrintCalendar::duration, Comparator.reverseOrder())
            .thenComparing(event -> event.start.toInstant());
    final YearMonth first, last;
    final int months, rows;
    private final Map<LocalDate, String> days = new HashMap<>();

    PrintCalendar(YearMonth first, int months, ZoneId zone, List<Event> events) {
        this.first = first;
        this.last = first.plusMonths(months - 1);
        this.months = months;
        int longest = 0;
        for (int i = 0; i < months; i++) {
            YearMonth month = first.plusMonths(i);
            longest = Math.max(longest, offset(month) + month.lengthOfMonth());
        }
        rows = longest;

        LocalDate from = first.atDay(1), through = last.atEndOfMonth();
        List<Event> sorted = EventDeduplicator.unique(events);
        sorted.sort(PRINT_ORDER);
        for (Event event : sorted) {
            LocalDate start = event.firstDay(zone), end = event.lastDay(zone);
            LocalDate day = start.isBefore(from) ? from : start;
            LocalDate lastDay = end.isAfter(through) ? through : end;
            String title = event.title.replaceAll("\\s+", " ").trim();
            if (title.isEmpty()) title = "(Untitled)";
            for (; !day.isAfter(lastDay); day = day.plusDays(1)) {
                String prefix = event.allDay ? "" : day.equals(start)
                        ? TIME.format(event.start.withZoneSameInstant(zone)) + " " : "Continues: ";
                days.putIfAbsent(day, prefix + title);
            }
        }
    }

    static int offset(YearMonth month) {
        return month.atDay(1).getDayOfWeek().getValue() - 1;
    }

    private static Duration duration(Event event) {
        return event.allDay
                ? Duration.ofDays(ChronoUnit.DAYS.between(event.start.toLocalDate(), event.end.toLocalDate()))
                : Duration.between(event.start, event.end);
    }

    String appointment(LocalDate day) {
        return days.get(day);
    }
}
