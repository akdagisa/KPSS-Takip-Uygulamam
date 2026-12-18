package com.kpssprep.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "target_exam_year", nullable = false)
    private int targetExamYear;

    @Column(name = "weekly_goal_minutes", nullable = false)
    private int weeklyGoalMinutes;

    @Column(nullable = false, length = 64)
    private String timezone;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public int getTargetExamYear() { return targetExamYear; }
    public void setTargetExamYear(int targetExamYear) { this.targetExamYear = targetExamYear; }
    public int getWeeklyGoalMinutes() { return weeklyGoalMinutes; }
    public void setWeeklyGoalMinutes(int weeklyGoalMinutes) { this.weeklyGoalMinutes = weeklyGoalMinutes; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public Instant getUpdatedAt() { return updatedAt; }
}
