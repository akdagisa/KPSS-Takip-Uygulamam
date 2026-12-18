package com.kpssprep.planner;

import com.kpssprep.common.StudyType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public final class TaskDtos {

    private TaskDtos() {
    }

    public record TaskResponse(
            Long id, LocalDate taskDate, LocalTime startTime, LocalTime endTime,
            Long subjectId, String subjectName, String subjectColor,
            Long topicId, String topicName,
            int plannedMinutes, long actualMinutes,
            StudyType studyType, TaskStatus status, Long carriedFromTaskId, String notes
    ) {
    }

    public record TaskRequest(
            Long subjectId,
            Long topicId,
            @NotNull(message = "Tarih zorunlu") LocalDate taskDate,
            LocalTime startTime,
            LocalTime endTime,
            /** Boş bırakılırsa başlangıç/bitiş saatinden hesaplanır. */
            @Min(1) @Max(1440) Integer plannedMinutes,
            @NotNull(message = "Çalışma türü zorunlu") StudyType studyType,
            String notes
    ) {
    }

    public record StatusRequest(@NotNull TaskStatus status) {
    }

    public record CarryOverRequest(@NotNull(message = "Hedef tarih zorunlu") LocalDate targetDate) {
    }
}
