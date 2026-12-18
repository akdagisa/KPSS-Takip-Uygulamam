package com.kpssprep.planner;

import com.kpssprep.common.AuditableEntity;
import com.kpssprep.common.StudyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Planlanmış bir çalışma görevi. Ders/konu ilişkileri id olarak tutulur:
 * plan modülü ders modülünün entity'lerine sıkı bağlanmaz, doğrulamayı SubjectLookup ile yapar.
 */
@Entity
@Table(name = "study_task")
public class StudyTask extends AuditableEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "subject_id")
    private Long subjectId;

    @Column(name = "topic_id")
    private Long topicId;

    @Column(name = "task_date", nullable = false)
    private LocalDate taskDate;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(name = "planned_minutes", nullable = false)
    private int plannedMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "study_type", nullable = false, length = 20)
    private StudyType studyType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status = TaskStatus.PLANNED;

    @Column(name = "carried_from_task_id")
    private Long carriedFromTaskId;

    @Column(columnDefinition = "text")
    private String notes;

    /** Aynı içerikte, başka bir güne ait yeni bir görev üretir (taşıma için). */
    public StudyTask copyFor(LocalDate newDate) {
        StudyTask copy = new StudyTask();
        copy.userId = userId;
        copy.subjectId = subjectId;
        copy.topicId = topicId;
        copy.taskDate = newDate;
        copy.startTime = startTime;
        copy.endTime = endTime;
        copy.plannedMinutes = plannedMinutes;
        copy.studyType = studyType;
        copy.notes = notes;
        copy.status = TaskStatus.PLANNED;
        copy.carriedFromTaskId = getId();
        return copy;
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getSubjectId() { return subjectId; }
    public void setSubjectId(Long subjectId) { this.subjectId = subjectId; }
    public Long getTopicId() { return topicId; }
    public void setTopicId(Long topicId) { this.topicId = topicId; }
    public LocalDate getTaskDate() { return taskDate; }
    public void setTaskDate(LocalDate taskDate) { this.taskDate = taskDate; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public int getPlannedMinutes() { return plannedMinutes; }
    public void setPlannedMinutes(int plannedMinutes) { this.plannedMinutes = plannedMinutes; }
    public StudyType getStudyType() { return studyType; }
    public void setStudyType(StudyType studyType) { this.studyType = studyType; }
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }
    public Long getCarriedFromTaskId() { return carriedFromTaskId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
