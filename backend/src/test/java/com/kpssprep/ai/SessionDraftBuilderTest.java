package com.kpssprep.ai;

import com.kpssprep.ai.QuickLogDtos.CatalogSubject;
import com.kpssprep.ai.QuickLogDtos.CatalogTopic;
import com.kpssprep.ai.QuickLogDtos.LlmExtraction;
import com.kpssprep.common.StudyType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SessionDraftBuilderTest {

    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 18, 21, 37);
    static final List<CatalogSubject> SUBJECTS = List.of(new CatalogSubject(1, "Türkçe"), new CatalogSubject(2, "Matematik"));
    static final List<CatalogTopic> TOPICS = List.of(
            new CatalogTopic(10, "Paragraf", 1, "Türkçe"),
            new CatalogTopic(20, "Oran-Orantı", 2, "Matematik"),
            new CatalogTopic(21, "Problemler", 2, "Matematik"));

    private static LlmExtraction x(String subject, String topic, String date, String start, String end, Integer dur,
                                   Integer solved, Integer c, Integer w, Integer b, String type) {
        return new LlmExtraction(subject, topic, date, start, end, dur, null, type, solved, c, w, b, null, null);
    }

    @Test
    void typicalSentenceToday() {
        // "Bugün 45 dk paragraf çözdüm, 30 soruda 24 doğru"
        var d = SessionDraftBuilder.build(x(null, "paragraf", null, null, null, 45, 30, 24, null, null, null), SUBJECTS, TOPICS, NOW);
        assertThat(d.topicId()).isEqualTo(10L);
        assertThat(d.subjectId()).isEqualTo(1L);                 // ders konudan çıkarıldı
        assertThat(d.date()).isEqualTo(NOW.toLocalDate());
        assertThat(d.endTime()).isEqualTo(LocalTime.of(21, 37)); // "şimdi bitti" varsayımı
        assertThat(d.startTime()).isEqualTo(LocalTime.of(20, 52));
        assertThat(d.studyType()).isEqualTo(StudyType.PRACTICE);  // soru var -> soru çözümü
        assertThat(d.wrongCount()).isEqualTo(6);                  // 30 - 24, kullanıcı uyarılır
        assertThat(d.warnings()).anyMatch(w -> w.contains("kalan 6 soru")).anyMatch(w -> w.contains("şimdi bittiği"));
    }

    @Test
    void turkishNormalizationMatchesTopic() {
        var d = SessionDraftBuilder.build(x("MATEMATİK", "oran orantı", "2026-12-17", "14:00", "15:30", null, null, null, null, null, "LEARNING"),
                SUBJECTS, TOPICS, NOW);
        assertThat(d.topicId()).isEqualTo(20L);
        assertThat(d.date()).isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(d.startTime()).isEqualTo(LocalTime.of(14, 0));
        assertThat(d.endTime()).isEqualTo(LocalTime.of(15, 30));
        assertThat(d.warnings()).isEmpty();
    }

    @Test
    void unknownTopicIsNotInventedButWarned() {
        var d = SessionDraftBuilder.build(x("Matematik", "Türev", null, null, null, 30, null, null, null, null, null), SUBJECTS, TOPICS, NOW);
        assertThat(d.subjectId()).isEqualTo(2L);
        assertThat(d.topicId()).isNull();
        assertThat(d.warnings()).anyMatch(w -> w.contains("\"Türev\" adında bir konu bulunamadı"));
    }

    @Test
    void topicFromOtherSubjectWinsAndIsExplained() {
        var d = SessionDraftBuilder.build(x("Türkçe", "Problemler", null, "10:00", "11:00", null, null, null, null, null, null), SUBJECTS, TOPICS, NOW);
        assertThat(d.subjectId()).isEqualTo(2L);
        assertThat(d.warnings()).anyMatch(w -> w.contains("Matematik dersinde"));
    }

    @Test
    void futureDateIsClampedToToday() {
        var d = SessionDraftBuilder.build(x(null, null, "2026-12-25", null, null, 30, null, null, null, null, null), SUBJECTS, TOPICS, NOW);
        assertThat(d.date()).isEqualTo(NOW.toLocalDate());
        assertThat(d.warnings()).anyMatch(w -> w.contains("Gelecek"));
    }

    @Test
    void pastDayWithoutTimeGetsDefaultStartAndWarning() {
        var d = SessionDraftBuilder.build(x(null, null, "2026-12-17", null, null, 90, null, null, null, null, null), SUBJECTS, TOPICS, NOW);
        assertThat(d.startTime()).isEqualTo(LocalTime.of(19, 0));
        assertThat(d.endTime()).isEqualTo(LocalTime.of(20, 30));
        assertThat(d.warnings()).anyMatch(w -> w.contains("varsayıldı"));
    }

    @Test
    void inconsistentAnswersAreRejected() {
        var d = SessionDraftBuilder.build(x(null, null, null, "10:00", "11:00", null, 10, 8, 5, 0, null), SUBJECTS, TOPICS, NOW);
        assertThat(d.questionsSolved()).isNull();
        assertThat(d.warnings()).anyMatch(w -> w.contains("fazla"));
    }

    @Test
    void nothingUnderstoodStillReturnsDraftWithWarning() {
        var d = SessionDraftBuilder.build(x(null, null, null, null, null, null, null, null, null, null, null), SUBJECTS, TOPICS, NOW);
        assertThat(d.startTime()).isNull();
        assertThat(d.studyType()).isEqualTo(StudyType.LEARNING);
        assertThat(d.warnings()).anyMatch(w -> w.contains("elle gir"));
    }

    @Test
    void textMatchScores() {
        assertThat(TextMatch.score("Oran-Orantı", "ORAN ORANTI")).isEqualTo(2);
        assertThat(TextMatch.score("İslamiyet Öncesi Türk Tarihi", "islamiyet öncesi")).isEqualTo(1);
        assertThat(TextMatch.score("Kümeler", "küm")).isZero(); // 4 harften kısa parça eşleşmez
    }
}
