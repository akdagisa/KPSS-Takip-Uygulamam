package com.kpssprep.report;

import com.kpssprep.report.ReportDtos.Insight;
import com.kpssprep.report.ReportDtos.SubjectStat;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReportInsightsTest {

    private static SubjectStat stat(String name, int c, int w, int pc, int pw) {
        return new SubjectStat(1L, name, "#000000", 60, 60, c, w, pc, pw);
    }

    @Test
    void accuracyNeedsMinimumData() {
        assertThat(ReportInsights.accuracy(10, 5)).isNull();      // 15 soru
        assertThat(ReportInsights.accuracy(15, 5)).isEqualTo(75); // 20 soru
    }

    @Test
    void improvingAndDecliningByAccuracyWithEnoughData() {
        var t = ReportInsights.trends(List.of(
                stat("Türkçe", 32, 8, 24, 16),    // %60 -> %80  gelişti
                stat("Matematik", 12, 18, 21, 9), // %70 -> %40  geriledi
                stat("Tarih", 21, 9, 20, 10),     // %67 -> %70  fark < 5: yorum yok
                stat("Coğrafya", 5, 2, 30, 10)    // bu dönem 7 soru: karşılaştırma yapılmaz
        ), Map.of());
        assertThat(t.improving()).extracting(Insight::area).containsExactly("Türkçe");
        assertThat(t.improving().getFirst().text()).contains("%60 → %80");
        assertThat(t.declining()).extracting(Insight::area).containsExactly("Matematik");
        assertThat(t.notes()).singleElement().asString().contains("1 derste");
    }

    @Test
    void examNetChangeAboveThresholdIsReported() {
        Map<String, BigDecimal> change = new LinkedHashMap<>();
        change.put("Türkçe", new BigDecimal("3.25"));
        change.put("Tarih", new BigDecimal("-2.50"));
        change.put("Coğrafya", new BigDecimal("1.00")); // eşik altı
        var t = ReportInsights.trends(List.of(), change);
        assertThat(t.improving()).singleElement().satisfies(i -> assertThat(i.text()).contains("+3,25"));
        assertThat(t.declining()).singleElement().satisfies(i -> assertThat(i.text()).contains("-2,50"));
    }

    @Test
    void suggestionsExplainThemselves() {
        List<String> s = ReportInsights.suggestions(55, 360, 8, 3, List.of("Coğrafya"), List.of("Matematik - Problemler"),
                2, List.of(new Insight("Matematik", "Matematik: soru çözümünde doğru oranı %70 → %40 (30 soru)")), false);
        assertThat(s).anySatisfy(x -> assertThat(x).contains("%55").contains("52 dk"));
        assertThat(s).anySatisfy(x -> assertThat(x).contains("3/8 görev atlandı"));
        assertThat(s).anySatisfy(x -> assertThat(x).contains("Coğrafya"));
        assertThat(s).anySatisfy(x -> assertThat(x).contains("2 konunun tekrarı gecikmiş"));
        assertThat(s).anySatisfy(x -> assertThat(x).isEqualTo(
                "Matematik için yanlış analizi oturumu planla: soru çözümünde doğru oranı %70 → %40 (30 soru)."));
        assertThat(s).anySatisfy(x -> assertThat(x).contains("Matematik - Problemler"));
    }

    @Test
    void noGoalJudgementWhilePeriodInProgress() {
        List<String> s = ReportInsights.suggestions(20, 360, 0, 0, List.of(), List.of(), 0, List.of(), true);
        assertThat(s).isEmpty();
    }
}
