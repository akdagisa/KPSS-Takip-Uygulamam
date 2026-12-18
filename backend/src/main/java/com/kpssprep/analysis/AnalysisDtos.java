package com.kpssprep.analysis;

import java.time.LocalDate;
import java.util.List;

public final class AnalysisDtos {

    private AnalysisDtos() {
    }

    public record ReasonResponse(String code, String text, int weight) {
    }

    public record Recommendation(
            Long topicId, String topicName, Long subjectId, String subjectName, String subjectColor,
            String status, int score, String summary, List<ReasonResponse> reasons, List<String> dataNotes
    ) {
    }

    public record WeakTopicReport(
            LocalDate generatedFor,
            int examsConsidered,
            int topicsAnalyzed,
            List<Recommendation> recommendations,
            /** Kullanıcıya gösterilecek genel uyarılar (ör. hiç deneme yok). */
            List<String> limitations
    ) {
    }
}
