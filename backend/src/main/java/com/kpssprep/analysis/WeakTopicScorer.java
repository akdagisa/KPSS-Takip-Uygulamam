package com.kpssprep.analysis;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Bir konunun ne kadar "risk altında" olduğunu ŞEFFAF sinyallerle puanlar.
 * Her sinyal hem bir ağırlık hem de kullanıcıya gösterilecek gerekçe metni üretir: kara kutu yok.
 *
 * Saf sınıf (DB/Spring yok). Eşikler bilinçli olarak sabit ve görünür tutuldu; veri biriktikçe ayarlanabilir.
 */
public final class WeakTopicScorer {

    /** Doğru oranı yorumu için gereken minimum soru sayısı. Altında "yeterli veri yok" denir. */
    public static final int MIN_QUESTIONS_FOR_ACCURACY = 20;
    public static final double LOW_ACCURACY_THRESHOLD = 0.60;
    public static final int STALE_DAYS = 21;

    private WeakTopicScorer() {
    }

    public enum Code { EXAM_WEAK, LOW_ACCURACY, REVIEW_OVERDUE, STALE, LOW_SELF_LEVEL, MARKED_NEEDS_REVISION }

    /** Bir konu için toplanmış ham veriler. */
    public record Signals(
            String status,
            Integer learningLevel,
            LocalDate nextReviewOn,
            LocalDate lastStudiedOn,   // hiç çalışılmadıysa null
            int recentCorrect,         // son 30 gün, soru çözümlerinden
            int recentWrong,
            int examsConsidered,       // son kaç deneme incelendi (en fazla 3)
            int examsMarkedWeak        // bunların kaçında eksik konu olarak işaretlendi
    ) {
    }

    public record Reason(Code code, String text, int weight) {
    }

    public record Score(int total, List<Reason> reasons, List<String> dataNotes) {
        public boolean flagged() {
            return !reasons.isEmpty();
        }
    }

    public static Score score(Signals s, LocalDate today) {
        List<Reason> reasons = new ArrayList<>();
        List<String> notes = new ArrayList<>();

        if (s.examsMarkedWeak() > 0) {
            reasons.add(new Reason(Code.EXAM_WEAK,
                    "Son " + s.examsConsidered() + " denemenin " + s.examsMarkedWeak() + " tanesinde eksik konu olarak işaretlendi",
                    30 * s.examsMarkedWeak()));
        }

        int answered = s.recentCorrect() + s.recentWrong();
        if (answered >= MIN_QUESTIONS_FOR_ACCURACY) {
            double acc = (double) s.recentCorrect() / answered;
            if (acc < LOW_ACCURACY_THRESHOLD) {
                int pct = (int) Math.round(acc * 100);
                reasons.add(new Reason(Code.LOW_ACCURACY,
                        "Son 30 günde doğru oranı %" + pct + " (" + s.recentCorrect() + "D / " + s.recentWrong() + "Y)",
                        10 + (int) Math.round((LOW_ACCURACY_THRESHOLD - acc) * 100)));
            }
        } else if (answered > 0) {
            notes.add("Doğru oranı yorumu için yeterli veri yok (son 30 günde " + answered + " soru, en az "
                    + MIN_QUESTIONS_FOR_ACCURACY + " gerekli)");
        }

        if (s.nextReviewOn() != null && s.nextReviewOn().isBefore(today)) {
            long late = ChronoUnit.DAYS.between(s.nextReviewOn(), today);
            reasons.add(new Reason(Code.REVIEW_OVERDUE, "Planlanan tekrar " + late + " gün gecikti", (int) Math.min(30, 5 + late)));
        }

        boolean studiedStatus = "IN_PROGRESS".equals(s.status()) || "COMPLETED".equals(s.status());
        if (studiedStatus && s.lastStudiedOn() != null) {
            long idle = ChronoUnit.DAYS.between(s.lastStudiedOn(), today);
            if (idle >= STALE_DAYS) {
                reasons.add(new Reason(Code.STALE, idle + " gündür bu konuda çalışma kaydı yok", (int) Math.min(20, idle / 3)));
            }
        }

        if (s.learningLevel() != null && s.learningLevel() <= 2) {
            reasons.add(new Reason(Code.LOW_SELF_LEVEL,
                    "Öğrenme seviyesini " + s.learningLevel() + "/5 olarak işaretledin", 10 * (3 - s.learningLevel())));
        }

        if ("NEEDS_REVISION".equals(s.status())) {
            reasons.add(new Reason(Code.MARKED_NEEDS_REVISION, "\"Tekrar gerekli\" olarak işaretli", 15));
        }

        reasons.sort((a, b) -> Integer.compare(b.weight(), a.weight()));
        int total = reasons.stream().mapToInt(Reason::weight).sum();
        return new Score(total, reasons, notes);
    }
}
