package com.kpssprep.subject;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/** Yapılmış bir tekrarın değiştirilemez kaydı (sadece eklenir, güncellenmez). */
@Entity
@Table(name = "topic_review")
public class TopicReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    private Topic topic;

    @Column(name = "reviewed_on", nullable = false)
    private LocalDate reviewedOn;

    @Column(nullable = false)
    private int quality;

    @Column(name = "stage_after", nullable = false)
    private int stageAfter;

    @Column(name = "next_review_on", nullable = false)
    private LocalDate nextReviewOn;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TopicReview() {
    }

    public TopicReview(Topic topic, LocalDate reviewedOn, int quality, int stageAfter, LocalDate nextReviewOn, String notes) {
        this.topic = topic;
        this.reviewedOn = reviewedOn;
        this.quality = quality;
        this.stageAfter = stageAfter;
        this.nextReviewOn = nextReviewOn;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Topic getTopic() { return topic; }
    public LocalDate getReviewedOn() { return reviewedOn; }
    public int getQuality() { return quality; }
    public int getStageAfter() { return stageAfter; }
    public LocalDate getNextReviewOn() { return nextReviewOn; }
    public String getNotes() { return notes; }
}
