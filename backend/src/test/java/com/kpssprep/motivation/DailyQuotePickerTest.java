package com.kpssprep.motivation;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.kpssprep.motivation.QuoteCategory.ATASOZU;
import static com.kpssprep.motivation.QuoteCategory.AYET;
import static com.kpssprep.motivation.QuoteCategory.SOZ;
import static org.assertj.core.api.Assertions.assertThat;

class DailyQuotePickerTest {

    private static final Set<QuoteCategory> ALL = EnumSet.allOf(QuoteCategory.class);
    private final Quote a = Quote.builtin(1, 1, AYET, "a");
    private final Quote b = Quote.builtin(2, 2, SOZ, "b");
    private final Quote c = Quote.builtin(3, 3, ATASOZU, "c");
    private final List<Quote> quotes = List.of(a, b, c);

    @Test
    void ayniGunHepAyniSoz() {
        LocalDate day = LocalDate.of(2026, 12, 19);
        assertThat(DailyQuotePicker.pick(quotes, ALL, day)).isEqualTo(DailyQuotePicker.pick(quotes, ALL, day));
    }

    @Test
    void ertesiGunSiradakiSozGelirVeListeDoner() {
        LocalDate day = LocalDate.of(2026, 12, 19);
        Quote first = DailyQuotePicker.pick(quotes, ALL, day).orElseThrow();
        Quote second = DailyQuotePicker.pick(quotes, ALL, day.plusDays(1)).orElseThrow();
        Quote fourth = DailyQuotePicker.pick(quotes, ALL, day.plusDays(3)).orElseThrow();
        assertThat(second).isNotEqualTo(first);
        assertThat(fourth).isEqualTo(first);   // 3 söz: 3 gün sonra başa döner
    }

    @Test
    void kapaliSozVeKapaliTurAtlanir() {
        a.setActive(false);
        for (int i = 0; i < 5; i++) {
            Quote q = DailyQuotePicker.pick(quotes, EnumSet.of(AYET, SOZ), LocalDate.of(2026, 1, 1).plusDays(i)).orElseThrow();
            assertThat(q).isEqualTo(b);   // a kapalı, c'nin türü (atasözü) kapalı
        }
    }

    @Test
    void uygunSozYoksaBosDoner() {
        assertThat(DailyQuotePicker.pick(quotes, EnumSet.noneOf(QuoteCategory.class), LocalDate.now())).isEmpty();
        assertThat(DailyQuotePicker.pick(List.of(), ALL, LocalDate.now())).isEmpty();
    }
}
