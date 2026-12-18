package com.kpssprep.mockexam;

import com.kpssprep.common.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "exam_type")
public class ExamType extends AuditableEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "wrongs_per_correct", precision = 5, scale = 2)
    private BigDecimal wrongsPerCorrect;

    @Column(columnDefinition = "text")
    private String description;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getWrongsPerCorrect() { return wrongsPerCorrect; }
    public void setWrongsPerCorrect(BigDecimal wrongsPerCorrect) { this.wrongsPerCorrect = wrongsPerCorrect; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
