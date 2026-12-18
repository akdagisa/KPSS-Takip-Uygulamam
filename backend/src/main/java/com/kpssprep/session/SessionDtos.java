package com.kpssprep.session;

import com.kpssprep.common.StudyType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.UUID;

public final class SessionDtos {

    private SessionDtos() {
    }

    public record SessionResponse(
            Long id, Long subjectId, String subjectName, String subjectColor,
            Long topicId, String topicName, Long taskId,
            Instant startedAt, Instant endedAt, int breakMinutes, Integer durationMinutes,
            StudyType studyType, SessionStatus status, SessionSource source,
            Integer questionsSolved, Integer correctCount, Integer wrongCount, Integer blankCount,
            Integer selfRating, String notes
    ) {
    }

    /** Soru/değerlendirme alanları: manuel kayıt, güncelleme ve kronometre bitirme ortak kullanır. */
    public record Outcome(
            @PositiveOrZero Integer breakMinutes,
            @PositiveOrZero Integer questionsSolved,
            @PositiveOrZero Integer correctCount,
            @PositiveOrZero Integer wrongCount,
            @PositiveOrZero Integer blankCount,
            @Min(1) @Max(5) Integer selfRating,
            String notes
    ) {
        public static Outcome empty() {
            return new Outcome(0, null, null, null, null, null, null);
        }
    }

    public record ManualSessionRequest(
            /** İstemcinin ürettiği UUID. Aynı istek tekrar gelirse yeni kayıt açılmaz (idempotency). */
            @NotNull(message = "clientRequestId zorunlu") UUID clientRequestId,
            Long subjectId,
            Long topicId,
            Long taskId,
            @NotNull(message = "Başlangıç zamanı zorunlu") Instant startedAt,
            @NotNull(message = "Bitiş zamanı zorunlu") Instant endedAt,
            @NotNull(message = "Çalışma türü zorunlu") StudyType studyType,
            @PositiveOrZero Integer breakMinutes,
            @PositiveOrZero Integer questionsSolved,
            @PositiveOrZero Integer correctCount,
            @PositiveOrZero Integer wrongCount,
            @PositiveOrZero Integer blankCount,
            @Min(1) @Max(5) Integer selfRating,
            String notes,
            boolean markTaskDone
    ) {
        Outcome outcome() {
            return new Outcome(breakMinutes, questionsSolved, correctCount, wrongCount, blankCount, selfRating, notes);
        }
    }

    public record UpdateSessionRequest(
            Long subjectId,
            Long topicId,
            @NotNull Instant startedAt,
            @NotNull Instant endedAt,
            @NotNull StudyType studyType,
            @PositiveOrZero Integer breakMinutes,
            @PositiveOrZero Integer questionsSolved,
            @PositiveOrZero Integer correctCount,
            @PositiveOrZero Integer wrongCount,
            @PositiveOrZero Integer blankCount,
            @Min(1) @Max(5) Integer selfRating,
            String notes
    ) {
        Outcome outcome() {
            return new Outcome(breakMinutes, questionsSolved, correctCount, wrongCount, blankCount, selfRating, notes);
        }
    }

    public record StartTimerRequest(
            @NotNull(message = "clientRequestId zorunlu") UUID clientRequestId,
            Long subjectId,
            Long topicId,
            Long taskId,
            @NotNull(message = "Çalışma türü zorunlu") StudyType studyType
    ) {
    }

    public record StopTimerRequest(
            @PositiveOrZero Integer breakMinutes,
            @PositiveOrZero Integer questionsSolved,
            @PositiveOrZero Integer correctCount,
            @PositiveOrZero Integer wrongCount,
            @PositiveOrZero Integer blankCount,
            @Min(1) @Max(5) Integer selfRating,
            String notes,
            boolean markTaskDone
    ) {
        Outcome outcome() {
            return new Outcome(breakMinutes, questionsSolved, correctCount, wrongCount, blankCount, selfRating, notes);
        }
    }

    /** created=false ise istek daha önce işlenmiş, mevcut kayıt döndürülüyor. */
    public record CreateResult(SessionResponse session, boolean created) {
    }
}
