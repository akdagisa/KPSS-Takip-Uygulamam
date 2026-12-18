package com.kpssprep.motivation;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * "Bugünün sözü" seçimi. Saf fonksiyon: veritabanı ya da saat bilmez, test etmesi kolaydır.
 *
 * <p>Rastgele DEĞİL, tarihe göre seçilir: gün numarası (1970'ten beri geçen gün) aday sayısına bölünür,
 * kalan sıradaki söz olur. Böylece aynı gün sayfa kaç kez yenilenirse yenilensin söz aynı kalır,
 * gece yarısı bir sonrakine geçer ve liste sırayla, hiçbir söz atlanmadan döner.
 */
final class DailyQuotePicker {

    private DailyQuotePicker() {
    }

    static Optional<Quote> pick(List<Quote> orderedQuotes, Set<QuoteCategory> enabled, LocalDate today) {
        List<Quote> candidates = orderedQuotes.stream()
                .filter(Quote::isActive)
                .filter(q -> enabled.contains(q.getCategory()))
                .toList();
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        int index = Math.floorMod(today.toEpochDay(), candidates.size());
        return Optional.of(candidates.get(index));
    }
}
