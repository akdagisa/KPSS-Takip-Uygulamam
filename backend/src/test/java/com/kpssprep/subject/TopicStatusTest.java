package com.kpssprep.subject;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TopicStatusTest {

    static final Instant T1 = Instant.parse("2026-12-18T10:00:00Z");
    static final Instant T2 = Instant.parse("2026-12-25T10:00:00Z");

    @Test
    void completionTimeIsSetOnceAndKeptThroughRevision() {
        Topic t = new Topic();
        t.changeStatus(TopicStatus.COMPLETED, T1);
        assertThat(t.getCompletedAt()).isEqualTo(T1);

        t.changeStatus(TopicStatus.NEEDS_REVISION, T2); // daha önce bitirilmişti: damga korunur
        t.changeStatus(TopicStatus.COMPLETED, T2);
        assertThat(t.getCompletedAt()).isEqualTo(T1);
    }

    @Test
    void goingBackToInProgressClearsCompletionTime() {
        Topic t = new Topic();
        t.changeStatus(TopicStatus.COMPLETED, T1);
        t.changeStatus(TopicStatus.IN_PROGRESS, T2);
        assertThat(t.getCompletedAt()).isNull();
    }
}
