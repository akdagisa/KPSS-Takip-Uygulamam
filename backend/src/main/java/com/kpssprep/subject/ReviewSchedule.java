package com.kpssprep.subject;

import java.time.LocalDate;

/**
 * Aralıklı tekrar kuralı (saf fonksiyon: Spring/DB yok -> kolay test edilir).
 *
 * Aşama -> sonraki tekrara kadar gün:  0 -> 1,  1 -> 7,  2 -> 30,  3+ -> 90
 *
 * Değerlendirme (quality, 1-5):
 *  - 1-2 "Zor"   : döngü başa döner (aşama 0, yarın tekrar), konu "Tekrar gerekli" olur.
 *  - 3   "Orta"  : bir aşama ilerler ama aralık yarıya iner (daha temkinli).
 *  - 4-5 "Kolay" : bir aşama ilerler, tam aralık.
 *
 * Neden basit bir kural? SM-2 gibi algoritmalar kart bazlı ezber için tasarlandı; konu bazlı KPSS
 * tekrarı için anlaşılır ve elle tahmin edilebilir bir kural daha kullanışlı. İleride değiştirilebilir.
 */
public final class ReviewSchedule {

    static final int[] INTERVAL_DAYS = {1, 7, 30, 90};

    private ReviewSchedule() {
    }

    public record Result(int stageAfter, LocalDate nextReviewOn, boolean needsRevision) {
    }

    /** Konu tamamlandığında ilk tekrar tarihi. */
    public static LocalDate firstReview(LocalDate completedOn) {
        return completedOn.plusDays(INTERVAL_DAYS[0]);
    }

    public static Result afterReview(int currentStage, int quality, LocalDate reviewedOn) {
        if (quality < 1 || quality > 5) {
            throw new IllegalArgumentException("quality 1-5 arasında olmalı");
        }
        if (quality <= 2) {
            return new Result(0, reviewedOn.plusDays(INTERVAL_DAYS[0]), true);
        }
        int stage = currentStage + 1;
        int days = INTERVAL_DAYS[Math.min(stage, INTERVAL_DAYS.length - 1)];
        if (quality == 3) {
            days = Math.max(1, (days + 1) / 2);
        }
        return new Result(stage, reviewedOn.plusDays(days), false);
    }
}
