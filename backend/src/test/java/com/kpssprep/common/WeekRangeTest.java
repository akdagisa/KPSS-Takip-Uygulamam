package com.kpssprep.common;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class WeekRangeTest {

    @Test
    void weekStartsOnMonday() {
        // 2026-12-18 Cuma
        WeekRange w = WeekRange.containing(LocalDate.of(2026, 12, 18));
        assertThat(w.start()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(w.endExclusive()).isEqualTo(LocalDate.of(2026, 12, 21));
    }

    @Test
    void sundayBelongsToSameWeekAndMondayStartsNewOne() {
        assertThat(WeekRange.containing(LocalDate.of(2026, 12, 20)).start()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(WeekRange.containing(LocalDate.of(2026, 12, 21)).start()).isEqualTo(LocalDate.of(2026, 12, 21));
    }

    @Test
    void instantsRespectTimezone() {
        WeekRange w = WeekRange.containing(LocalDate.of(2026, 12, 18));
        // İstanbul UTC+3: Pazartesi 00:00 yerel = Pazar 21:00 UTC
        assertThat(w.startInstant(ZoneId.of("Europe/Istanbul"))).isEqualTo(Instant.parse("2026-12-13T21:00:00Z"));
    }

    @Test
    void previousWeek() {
        WeekRange w = WeekRange.containing(LocalDate.of(2026, 12, 18)).previous();
        assertThat(w.start()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(w.endExclusive()).isEqualTo(LocalDate.of(2026, 12, 14));
    }
}
