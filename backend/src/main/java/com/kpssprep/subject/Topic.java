package com.kpssprep.subject;

import com.kpssprep.common.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Not: "gerçekleşen çalışma süresi" ve "son çalışma tarihi" burada SAKLANMAZ.
 * Bunlar study_session kayıtlarından hesaplanır (tek doğruluk kaynağı).
 */
@Entity
@Table(name = "topic")
public class Topic extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TopicStatus status = TopicStatus.NOT_STARTED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority = Priority.MEDIUM;

    @Column(name = "estimated_minutes")
    private Integer estimatedMinutes;

    @Column(name = "learning_level")
    private Integer learningLevel;

    @Column(name = "last_reviewed_on")
    private LocalDate lastReviewedOn;

    @Column(name = "next_review_on")
    private LocalDate nextReviewOn;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** Aralıklı tekrar döngüsündeki aşama (V2). Bkz. ReviewSchedule. */
    @Column(name = "review_stage", nullable = false)
    private int reviewStage;

    public Subject getSubject() { return subject; }
    public void setSubject(Subject subject) { this.subject = subject; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public TopicStatus getStatus() { return status; }
    public void setStatus(TopicStatus status) { this.status = status; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }
    public Integer getLearningLevel() { return learningLevel; }
    public void setLearningLevel(Integer learningLevel) { this.learningLevel = learningLevel; }
    public LocalDate getLastReviewedOn() { return lastReviewedOn; }
    public void setLastReviewedOn(LocalDate lastReviewedOn) { this.lastReviewedOn = lastReviewedOn; }
    public LocalDate getNextReviewOn() { return nextReviewOn; }
    public void setNextReviewOn(LocalDate nextReviewOn) { this.nextReviewOn = nextReviewOn; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public int getReviewStage() { return reviewStage; }
    public void setReviewStage(int reviewStage) { this.reviewStage = reviewStage; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
