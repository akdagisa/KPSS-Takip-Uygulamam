package com.kpssprep.mockexam;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "mock_exam_result")
public class MockExamResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mock_exam_id", nullable = false)
    private MockExam mockExam;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(name = "correct_count", nullable = false)
    private int correctCount;

    @Column(name = "wrong_count", nullable = false)
    private int wrongCount;

    @Column(name = "blank_count", nullable = false)
    private int blankCount;

    protected MockExamResult() {
    }

    public MockExamResult(Long subjectId, int correctCount, int wrongCount, int blankCount) {
        this.subjectId = subjectId;
        this.correctCount = correctCount;
        this.wrongCount = wrongCount;
        this.blankCount = blankCount;
    }

    void updateCounts(int correct, int wrong, int blank) {
        this.correctCount = correct;
        this.wrongCount = wrong;
        this.blankCount = blank;
    }

    public Long getId() { return id; }
    public MockExam getMockExam() { return mockExam; }
    void setMockExam(MockExam mockExam) { this.mockExam = mockExam; }
    public Long getSubjectId() { return subjectId; }
    public int getCorrectCount() { return correctCount; }
    public int getWrongCount() { return wrongCount; }
    public int getBlankCount() { return blankCount; }
}
