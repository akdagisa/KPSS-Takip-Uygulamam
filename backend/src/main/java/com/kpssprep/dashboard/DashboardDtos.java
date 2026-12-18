package com.kpssprep.dashboard;

import com.kpssprep.calendar.CalendarDtos.UpcomingItem;
import com.kpssprep.mockexam.ExamDtos.MockExamResponse;
import com.kpssprep.planner.TaskDtos.TaskResponse;
import com.kpssprep.subject.SubjectDtos.TopicResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record DayPoint(LocalDate date, long minutes) {
    }

    /** goalMinutes: o haftaki hedef. Not: hedef geçmişi tutulmadığı için şimdilik mevcut hedef kullanılır. */
    public record WeekPoint(LocalDate weekStart, long minutes, int goalMinutes) {
    }

    public record NetPoint(Long examId, String name, LocalDate date, BigDecimal net) {
    }

    public record TopicCounts(long total, long notStarted, long inProgress, long completed, long needsRevision) {
    }

    public record DashboardResponse(
            int targetExamYear,
            LocalDate today,
            int weeklyGoalMinutes,
            long totalMinutes,
            long thisWeekMinutes,
            long lastWeekMinutes,
            int goalPercent,
            long questionsThisWeek,
            TopicCounts topicCounts,
            List<TopicResponse> reviewDue,
            List<TaskResponse> todayTasks,
            MockExamResponse lastExam,
            /** Son deneme ile bir önceki arasındaki toplam net farkı; iki deneme yoksa null. */
            BigDecimal netChange,
            List<NetPoint> netTrend,
            List<DayPoint> thisWeekDaily,
            List<WeekPoint> weeklyTrend,
            List<UpcomingItem> upcoming,
            /** Takvimde kullanıcının girdiği ilk gelecek KPSS etkinliği; yoksa null (tarih uydurulmaz). */
            UpcomingItem nextKpss
    ) {
    }
}
