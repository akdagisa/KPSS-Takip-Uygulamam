package com.kpssprep.ai;

import com.kpssprep.common.StudyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class QuickLogDtos {

    private QuickLogDtos() {
    }

    public record QuickLogRequest(@NotBlank(message = "Metin boş olamaz") @Size(max = 500, message = "En fazla 500 karakter") String text) {
    }

    /** Modelin cümleden çıkardığı ham alanlar (JSON şeması ile zorlanır). Hepsi opsiyonel. */
    public record LlmExtraction(
            String subject, String topic, String date, String startTime, String endTime,
            Integer durationMinutes, Integer breakMinutes, String studyType,
            Integer questionsSolved, Integer correct, Integer wrong, Integer blank, Integer selfRating, String notes
    ) {
    }

    /**
     * Kullanıcıya gösterilecek TASLAK. Hiçbir şey kaydedilmez: frontend bunu manuel kayıt formuna doldurur,
     * kullanıcı kontrol edip kaydeder (mevcut idempotent POST /api/sessions ile).
     */
    public record SessionDraft(
            Long subjectId, String subjectName, Long topicId, String topicName,
            LocalDate date, LocalTime startTime, LocalTime endTime,
            int breakMinutes, StudyType studyType,
            Integer questionsSolved, Integer correctCount, Integer wrongCount, Integer blankCount,
            Integer selfRating, String notes,
            List<String> warnings
    ) {
    }

    /** Ders/konu kataloğundan bir satır (eşleme için). */
    public record CatalogTopic(long topicId, String topicName, long subjectId, String subjectName) {
    }

    public record CatalogSubject(long subjectId, String subjectName) {
    }
}
