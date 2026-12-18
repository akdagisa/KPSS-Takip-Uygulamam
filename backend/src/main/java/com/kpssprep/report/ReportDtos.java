package com.kpssprep.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {

    private ReportDtos() {
    }

    public enum Kind { WEEKLY, MONTHLY }

    public record SubjectStat(Long subjectId, String subjectName, String subjectColor,
                              long minutes, long previousMinutes,
                              int correct, int wrong, int previousCorrect, int previousWrong) {
        public int answered() { return correct + wrong; }
        public int previousAnswered() { return previousCorrect + previousWrong; }
    }

    public record ExamSummary(Long id, String name, LocalDate date, BigDecimal totalNet, BigDecimal changeFromPrevious) {
    }

    public record CompletedTopic(Long id, String name, String subjectName, LocalDate completedOn) {
    }

    public record Insight(String area, String text) {
    }

    public record BreakdownPoint(String label, LocalDate start, long minutes) {
    }

    public record PeriodReport(
            Kind kind,
            String title,
            LocalDate from,
            LocalDate toInclusive,
            boolean inProgress,
            // Süre ve hedef
            int goalMinutes,
            long actualMinutes,
            long previousMinutes,
            int goalPercent,
            List<BreakdownPoint> breakdown,
            // Plan uyumu
            int tasksPlanned,
            int tasksDone,
            int tasksSkipped,
            long plannedMinutes,
            // Soru çözümü
            int questionsSolved,
            int correct,
            int wrong,
            Integer accuracyPercent,          // yeterli veri yoksa null
            Integer previousAccuracyPercent,
            // Dersler, konular, denemeler
            List<SubjectStat> subjects,
            List<CompletedTopic> completedTopics,
            int reviewsDone,
            List<ExamSummary> exams,
            // Yorumlar
            List<Insight> improving,
            List<Insight> declining,
            List<String> suggestions,
            List<String> dataNotes
    ) {
    }
}
