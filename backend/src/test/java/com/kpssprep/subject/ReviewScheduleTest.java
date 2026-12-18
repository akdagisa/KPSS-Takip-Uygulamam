package com.kpssprep.subject;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReviewScheduleTest {

    private static final LocalDate D = LocalDate.of(2026, 12, 18);

    @Test
    void firstReviewIsNextDay() {
        assertThat(ReviewSchedule.firstReview(D)).isEqualTo(D.plusDays(1));
    }

    @Test
    void easyReviewsWalkThroughIntervals() {
        var r1 = ReviewSchedule.afterReview(0, 5, D);
        assertThat(r1.stageAfter()).isEqualTo(1);
        assertThat(r1.nextReviewOn()).isEqualTo(D.plusDays(7));
        var r2 = ReviewSchedule.afterReview(1, 4, D);
        assertThat(r2.nextReviewOn()).isEqualTo(D.plusDays(30));
        var r3 = ReviewSchedule.afterReview(2, 5, D);
        assertThat(r3.nextReviewOn()).isEqualTo(D.plusDays(90));
        var r4 = ReviewSchedule.afterReview(7, 5, D); // son aralıkta kalır
        assertThat(r4.nextReviewOn()).isEqualTo(D.plusDays(90));
        assertThat(r4.needsRevision()).isFalse();
    }

    @Test
    void mediumHalvesTheInterval() {
        assertThat(ReviewSchedule.afterReview(0, 3, D).nextReviewOn()).isEqualTo(D.plusDays(4));  // 7 -> 4
        assertThat(ReviewSchedule.afterReview(1, 3, D).nextReviewOn()).isEqualTo(D.plusDays(15)); // 30 -> 15
    }

    @Test
    void hardResetsCycleAndFlagsRevision() {
        var r = ReviewSchedule.afterReview(3, 2, D);
        assertThat(r.stageAfter()).isZero();
        assertThat(r.nextReviewOn()).isEqualTo(D.plusDays(1));
        assertThat(r.needsRevision()).isTrue();
    }

    @Test
    void rejectsInvalidQuality() {
        assertThatThrownBy(() -> ReviewSchedule.afterReview(0, 0, D)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReviewSchedule.afterReview(0, 6, D)).isInstanceOf(IllegalArgumentException.class);
    }
}
