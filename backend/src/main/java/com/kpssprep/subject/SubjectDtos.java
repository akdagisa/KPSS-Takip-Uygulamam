package com.kpssprep.subject;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public final class SubjectDtos {

    private SubjectDtos() {
    }

    public record SubjectResponse(Long id, String name, String color, int sortOrder,
                                  long topicCount, long completedTopicCount) {
    }

    public record SubjectRequest(
            @NotBlank(message = "Ders adı boş olamaz") @Size(max = 100) String name,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "Renk #RRGGBB biçiminde olmalı") String color,
            Integer sortOrder
    ) {
    }

    public record TopicResponse(
            Long id, Long subjectId, String subjectName, String name,
            TopicStatus status, Priority priority,
            Integer estimatedMinutes, long actualMinutes,
            Integer learningLevel, Instant lastStudiedAt,
            LocalDate lastReviewedOn, LocalDate nextReviewOn, String notes
    ) {
    }

    public record TopicRequest(
            @NotBlank(message = "Konu adı boş olamaz") @Size(max = 200) String name,
            TopicStatus status,
            Priority priority,
            @Min(value = 1, message = "Tahmini süre pozitif olmalı") Integer estimatedMinutes,
            @Min(1) @Max(5) Integer learningLevel,
            LocalDate lastReviewedOn,
            LocalDate nextReviewOn,
            String notes,
            Integer sortOrder
    ) {
    }
}
