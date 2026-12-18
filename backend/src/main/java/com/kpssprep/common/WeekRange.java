package com.kpssprep.common;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

/**
 * Pazartesi başlayan bir hafta. [start, endExclusive) — yarı açık aralık:
 * sınır günleri iki haftaya birden sayılmaz.
 */
public record WeekRange(LocalDate start, LocalDate endExclusive) {

    public static WeekRange containing(LocalDate date) {
        LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new WeekRange(monday, monday.plusWeeks(1));
    }

    public WeekRange previous() {
        return new WeekRange(start.minusWeeks(1), start);
    }

    public Instant startInstant(ZoneId zone) {
        return start.atStartOfDay(zone).toInstant();
    }

    public Instant endInstant(ZoneId zone) {
        return endExclusive.atStartOfDay(zone).toInstant();
    }
}
