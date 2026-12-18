package com.kpssprep.mockexam;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ExamDtos {

    private ExamDtos() {
    }

    public record ExamTypeResponse(Long id, String name, BigDecimal wrongsPerCorrect, String description) {
    }

    public record ExamTypeRequest(
            @NotBlank @Size(max = 100) String name,
            /** Boş = yanlış cezası yok. */
            @DecimalMin(value = "0.01", message = "Pozitif bir değer olmalı") BigDecimal wrongsPerCorrect,
            String description
    ) {
    }

    public record ResultRequest(
            @NotNull(message = "Ders zorunlu") Long subjectId,
            @NotNull @PositiveOrZero Integer correctCount,
            @NotNull @PositiveOrZero Integer wrongCount,
            @NotNull @PositiveOrZero Integer blankCount
    ) {
    }

    public record MockExamRequest(
            @NotBlank(message = "Deneme adı zorunlu") @Size(max = 200) String name,
            @NotNull(message = "Tarih zorunlu") LocalDate examDate,
            @NotNull(message = "Sınav türü zorunlu") Long examTypeId,
            String evaluation,
            @NotEmpty(message = "En az bir ders sonucu girilmeli") List<@Valid ResultRequest> results,
            List<Long> weakTopicIds
    ) {
    }

    public record ResultResponse(Long subjectId, String subjectName, String subjectColor,
                                 int correctCount, int wrongCount, int blankCount, BigDecimal net) {
    }

    public record WeakTopicResponse(Long id, String name, Long subjectId, String subjectName) {
    }

    public record MockExamResponse(
            Long id, String name, LocalDate examDate,
            Long examTypeId, String examTypeName, BigDecimal wrongsPerCorrect,
            String evaluation,
            List<ResultResponse> results,
            int totalCorrect, int totalWrong, int totalBlank, BigDecimal totalNet,
            List<WeakTopicResponse> weakTopics
    ) {
    }
}
