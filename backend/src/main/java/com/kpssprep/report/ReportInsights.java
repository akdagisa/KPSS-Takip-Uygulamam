package com.kpssprep.report;

import com.kpssprep.report.ReportDtos.Insight;
import com.kpssprep.report.ReportDtos.SubjectStat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Rapor yorumlarını üreten saf kurallar (DB/Spring yok, doğrudan unit test edilir).
 * İlke: yeterli veri yoksa yorum yapma; yorum yaparsan dayandığı sayıyı yaz.
 */
public final class ReportInsights {

    public static final int MIN_ANSWERS = 20;          // doğru oranı karşılaştırması için, her iki dönemde
    public static final int MIN_ACCURACY_DELTA = 5;    // yüzde puan
    public static final BigDecimal MIN_NET_DELTA = BigDecimal.valueOf(2);

    private ReportInsights() {
    }

    public record Trends(List<Insight> improving, List<Insight> declining, List<String> notes) {
    }

    /** Doğru oranı (%) veya yeterli veri yoksa null. */
    public static Integer accuracy(int correct, int wrong) {
        int n = correct + wrong;
        return n < MIN_ANSWERS ? null : (int) Math.round(correct * 100.0 / n);
    }

    /**
     * @param subjectNetChange dönemdeki son denemenin bir önceki denemeye göre ders bazında net farkı
     *                         (yalnızca iki denemede de bulunan dersler)
     */
    public static Trends trends(List<SubjectStat> subjects, Map<String, BigDecimal> subjectNetChange) {
        List<Insight> up = new ArrayList<>();
        List<Insight> down = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        int skipped = 0;

        for (SubjectStat s : subjects) {
            if (s.answered() >= MIN_ANSWERS && s.previousAnswered() >= MIN_ANSWERS) {
                int now = accuracy(s.correct(), s.wrong());
                int before = accuracy(s.previousCorrect(), s.previousWrong());
                int d = now - before;
                String text = s.subjectName() + ": soru çözümünde doğru oranı %" + before + " → %" + now
                        + " (" + s.answered() + " soru)";
                if (d >= MIN_ACCURACY_DELTA) up.add(new Insight(s.subjectName(), text));
                else if (d <= -MIN_ACCURACY_DELTA) down.add(new Insight(s.subjectName(), text));
            } else if (s.answered() > 0 || s.previousAnswered() > 0) {
                skipped++;
            }
        }
        subjectNetChange.forEach((subject, delta) -> {
            String text = subject + ": son denemede net " + signedTr(delta) + " değişti (bir önceki denemeye göre)";
            if (delta.compareTo(MIN_NET_DELTA) >= 0) up.add(new Insight(subject, text));
            else if (delta.compareTo(MIN_NET_DELTA.negate()) <= 0) down.add(new Insight(subject, text));
        });
        if (skipped > 0) {
            notes.add(skipped + " derste doğru oranı karşılaştırması yapılmadı: iki dönemde de en az "
                    + MIN_ANSWERS + " soru gerekli.");
        }
        return new Trends(up, down, notes);
    }

    /** Türkçe sayı biçimi: ondalık ayırıcı virgül, işaret her zaman yazılır (ör. +4,50 / -2,25). */
    static String signedTr(BigDecimal v) {
        String n = v.setScale(2, java.math.RoundingMode.HALF_UP).abs().toPlainString().replace('.', ',');
        return (v.signum() < 0 ? "-" : "+") + n;
    }

    /** Gelecek dönem için kurala dayalı, gerekçeli öneriler. */
    public static List<String> suggestions(int goalPercent, int weeklyGoalMinutes, int tasksPlanned, int tasksSkipped,
                                           List<String> idleSubjects, List<String> priorityTopics,
                                           int overdueReviews, List<Insight> declining, boolean inProgress) {
        List<String> out = new ArrayList<>();
        if (!inProgress && goalPercent < 80) {
            int daily = (int) Math.ceil(weeklyGoalMinutes / 7.0);
            // Not: "%79'unda" gibi sayıya bağlı ekler sayının okunuşuna göre değişir; ek gerektirmeyen kalıp kullanıyoruz.
            out.add("Hedefe ulaşma oranı %" + goalPercent + " oldu. Gelecek dönemde günde ortalama " + daily
                    + " dk ayırmayı planla; kısa ama düzenli oturumlar daha sürdürülebilir.");
        } else if (!inProgress && goalPercent >= 120) {
            out.add("Hedefini %" + goalPercent + " oranında aştın. Bu tempo birkaç hafta sürerse haftalık hedefi artırmayı düşünebilirsin.");
        }
        if (tasksPlanned > 0 && tasksSkipped * 4 >= tasksPlanned && tasksSkipped >= 2) {
            out.add(tasksSkipped + "/" + tasksPlanned + " görev atlandı. Plan, gerçekte ayırabildiğin süreye göre fazla yüklü olabilir.");
        }
        if (!idleSubjects.isEmpty()) {
            out.add("Bu dönemde hiç çalışılmayan, devam eden konusu olan dersler: " + String.join(", ", idleSubjects) + ".");
        }
        if (overdueReviews > 0) {
            out.add(overdueReviews + " konunun tekrarı gecikmiş durumda. Analiz sayfasından tekrar takvimini kontrol et.");
        }
        for (Insight d : declining) {
            out.add(d.area() + " için yanlış analizi oturumu planla: " + d.text().substring(d.text().indexOf(':') + 2) + ".");
        }
        if (!priorityTopics.isEmpty()) {
            out.add("Eksik konu analizine göre öncelikli konular: " + String.join(", ", priorityTopics) + ".");
        }
        return out;
    }
}
