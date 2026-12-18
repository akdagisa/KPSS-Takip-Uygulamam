package com.kpssprep.mockexam;

import com.kpssprep.common.AuditableEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bir deneme sınavı. Sonuçlar (ders bazında D/Y/B) bu aggregate'in parçasıdır:
 * deneme silinince sonuçlar da silinir, sonuçlar denemeden bağımsız yaşamaz.
 */
@Entity
@Table(name = "mock_exam")
public class MockExam extends AuditableEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exam_type_id", nullable = false)
    private ExamType examType;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "exam_date", nullable = false)
    private LocalDate examDate;

    /** Kayıt anındaki net kuralının kopyası (snapshot). */
    @Column(name = "wrongs_per_correct", precision = 5, scale = 2)
    private BigDecimal wrongsPerCorrect;

    @Column(columnDefinition = "text")
    private String evaluation;

    @OneToMany(mappedBy = "mockExam", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<MockExamResult> results = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "mock_exam_weak_topic", joinColumns = @JoinColumn(name = "mock_exam_id"))
    @Column(name = "topic_id")
    private Set<Long> weakTopicIds = new LinkedHashSet<>();

    /**
     * Sonuçları yerinde günceller: aynı ders için mevcut satır güncellenir, olmayan eklenir, kalan silinir.
     * Neden "hepsini sil + yeniden ekle" değil? Hibernate flush sırasında INSERT'leri DELETE'lerden önce
     * çalıştırır; aynı ders yeniden eklenince (mock_exam_id, subject_id) unique kısıtı patlar.
     */
    public void syncResults(List<MockExamResult> incoming) {
        Map<Long, MockExamResult> bySubject = new HashMap<>();
        for (MockExamResult r : incoming) {
            bySubject.put(r.getSubjectId(), r);
        }
        results.removeIf(existing -> !bySubject.containsKey(existing.getSubjectId()));
        for (MockExamResult existing : results) {
            MockExamResult in = bySubject.remove(existing.getSubjectId());
            existing.updateCounts(in.getCorrectCount(), in.getWrongCount(), in.getBlankCount());
        }
        for (MockExamResult added : bySubject.values()) {
            added.setMockExam(this);
            results.add(added);
        }
    }

    public void replaceWeakTopics(Set<Long> topicIds) {
        weakTopicIds.clear();
        weakTopicIds.addAll(topicIds);
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public ExamType getExamType() { return examType; }
    public void setExamType(ExamType examType) { this.examType = examType; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDate getExamDate() { return examDate; }
    public void setExamDate(LocalDate examDate) { this.examDate = examDate; }
    public BigDecimal getWrongsPerCorrect() { return wrongsPerCorrect; }
    public void setWrongsPerCorrect(BigDecimal wrongsPerCorrect) { this.wrongsPerCorrect = wrongsPerCorrect; }
    public String getEvaluation() { return evaluation; }
    public void setEvaluation(String evaluation) { this.evaluation = evaluation; }
    public List<MockExamResult> getResults() { return results; }
    public Set<Long> getWeakTopicIds() { return weakTopicIds; }
}
