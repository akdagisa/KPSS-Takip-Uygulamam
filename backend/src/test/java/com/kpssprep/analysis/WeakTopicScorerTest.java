package com.kpssprep.analysis;

import com.kpssprep.analysis.WeakTopicScorer.Code;
import com.kpssprep.analysis.WeakTopicScorer.Signals;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WeakTopicScorerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    private static Signals base() {
        return new Signals("IN_PROGRESS", null, null, TODAY.minusDays(2), 0, 0, 3, 0);
    }

    @Test
    void healthyTopicIsNotFlagged() {
        var s = WeakTopicScorer.score(base(), TODAY);
        assertThat(s.flagged()).isFalse();
        assertThat(s.total()).isZero();
    }

    @Test
    void examWeaknessIsExplainedWithCounts() {
        var s = WeakTopicScorer.score(new Signals("IN_PROGRESS", null, null, TODAY, 0, 0, 3, 2), TODAY);
        assertThat(s.reasons()).singleElement().satisfies(r -> {
            assertThat(r.code()).isEqualTo(Code.EXAM_WEAK);
            assertThat(r.text()).isEqualTo("Son 3 denemenin 2 tanesinde eksik konu olarak işaretlendi");
            assertThat(r.weight()).isEqualTo(60);
        });
    }

    @Test
    void lowAccuracyNeedsEnoughData() {
        // 10 soru: yorum YAPILMAZ, sadece veri notu düşülür.
        var few = WeakTopicScorer.score(new Signals("IN_PROGRESS", null, null, TODAY, 3, 7, 0, 0), TODAY);
        assertThat(few.flagged()).isFalse();
        assertThat(few.dataNotes()).singleElement().asString().contains("yeterli veri yok");

        // 25 soru, %40 doğru: işaretlenir.
        var many = WeakTopicScorer.score(new Signals("IN_PROGRESS", null, null, TODAY, 10, 15, 0, 0), TODAY);
        assertThat(many.reasons()).extracting(WeakTopicScorer.Reason::code).containsExactly(Code.LOW_ACCURACY);
        assertThat(many.reasons().getFirst().text()).contains("%40");
    }

    @Test
    void goodAccuracyIsNotFlagged() {
        var s = WeakTopicScorer.score(new Signals("IN_PROGRESS", null, null, TODAY, 20, 5, 0, 0), TODAY);
        assertThat(s.flagged()).isFalse();
    }

    @Test
    void overdueReviewAndStaleness() {
        var s = WeakTopicScorer.score(
                new Signals("COMPLETED", null, TODAY.minusDays(4), TODAY.minusDays(30), 0, 0, 0, 0), TODAY);
        assertThat(s.reasons()).extracting(WeakTopicScorer.Reason::code)
                .containsExactlyInAnyOrder(Code.REVIEW_OVERDUE, Code.STALE);
        assertThat(s.reasons()).anySatisfy(r -> assertThat(r.text()).isEqualTo("Planlanan tekrar 4 gün gecikti"));
        assertThat(s.reasons()).anySatisfy(r -> assertThat(r.text()).isEqualTo("30 gündür bu konuda çalışma kaydı yok"));
    }

    @Test
    void neverStudiedTopicIsNotCalledStale() {
        // Hiç oturum yoksa "X gündür çalışılmadı" gibi kesin bir çıkarım yapılmaz.
        var s = WeakTopicScorer.score(new Signals("COMPLETED", null, null, null, 0, 0, 0, 0), TODAY);
        assertThat(s.flagged()).isFalse();
    }

    @Test
    void reasonsAreSortedByWeightAndSummed() {
        var s = WeakTopicScorer.score(new Signals("NEEDS_REVISION", 1, null, TODAY, 0, 0, 3, 1), TODAY);
        assertThat(s.reasons()).extracting(WeakTopicScorer.Reason::code)
                .containsExactly(Code.EXAM_WEAK, Code.LOW_SELF_LEVEL, Code.MARKED_NEEDS_REVISION);
        assertThat(s.total()).isEqualTo(30 + 20 + 15);
    }
}
