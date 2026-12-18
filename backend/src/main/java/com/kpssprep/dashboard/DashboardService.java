package com.kpssprep.dashboard;

import com.kpssprep.calendar.CalendarDtos.UpcomingItem;
import com.kpssprep.calendar.CalendarService;
import com.kpssprep.common.WeekRange;
import com.kpssprep.dashboard.DashboardDtos.DashboardResponse;
import com.kpssprep.dashboard.DashboardDtos.NetPoint;
import com.kpssprep.dashboard.DashboardDtos.TopicCounts;
import com.kpssprep.mockexam.ExamDtos.MockExamResponse;
import com.kpssprep.mockexam.MockExamService;
import com.kpssprep.planner.StudyTaskService;
import com.kpssprep.settings.SettingsService;
import com.kpssprep.settings.UserSettings;
import com.kpssprep.subject.SubjectDtos.TopicResponse;
import com.kpssprep.subject.TopicService;
import com.kpssprep.subject.TopicStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Sadece okur ve birleştirir; kendi tablosu ve iş kuralı yoktur. */
@Service
public class DashboardService {

    static final int NET_TREND_SIZE = 10;
    static final int WEEKLY_TREND_SIZE = 8;
    static final int REVIEW_LIST_SIZE = 8;
    static final int UPCOMING_DAYS = 60;
    static final int UPCOMING_LIMIT = 6;
    static final int KPSS_HORIZON_DAYS = 730;

    private final SettingsService settings;
    private final StudyStatsService stats;
    private final TopicService topics;
    private final StudyTaskService tasks;
    private final MockExamService exams;
    private final CalendarService calendar;

    public DashboardService(SettingsService settings, StudyStatsService stats, TopicService topics,
                            StudyTaskService tasks, MockExamService exams, CalendarService calendar) {
        this.calendar = calendar;
        this.settings = settings;
        this.stats = stats;
        this.topics = topics;
        this.tasks = tasks;
        this.exams = exams;
    }

    @Transactional(readOnly = true)
    public DashboardResponse build() {
        UserSettings us = settings.load();
        LocalDate today = settings.today();
        WeekRange week = WeekRange.containing(today);

        long thisWeek = stats.minutesIn(week);
        long lastWeek = stats.minutesIn(week.previous());
        int goalPercent = goalPercent(thisWeek, us.getWeeklyGoalMinutes());

        List<TopicResponse> allTopics = topics.list(null, null);
        TopicCounts counts = new TopicCounts(
                allTopics.size(),
                count(allTopics, TopicStatus.NOT_STARTED),
                count(allTopics, TopicStatus.IN_PROGRESS),
                count(allTopics, TopicStatus.COMPLETED),
                count(allTopics, TopicStatus.NEEDS_REVISION));
        List<TopicResponse> reviewDue = topics.dueForReview(today).stream().limit(REVIEW_LIST_SIZE).toList();

        List<MockExamResponse> examList = exams.list(); // yeniden eskiye
        MockExamResponse last = examList.isEmpty() ? null : examList.get(0);
        BigDecimal netChange = examList.size() < 2 ? null
                : examList.get(0).totalNet().subtract(examList.get(1).totalNet());
        List<NetPoint> trend = new ArrayList<>(examList.stream().limit(NET_TREND_SIZE)
                .map(e -> new NetPoint(e.id(), e.name(), e.examDate(), e.totalNet()))
                .toList());
        Collections.reverse(trend); // grafik için eskiden yeniye

        List<UpcomingItem> upcoming = calendar.upcoming(UPCOMING_DAYS, UPCOMING_LIMIT);
        UpcomingItem nextKpss = calendar.upcoming(KPSS_HORIZON_DAYS, 200).stream()
                .filter(i -> "KPSS".equals(i.category())).findFirst().orElse(null);

        return new DashboardResponse(
                us.getTargetExamYear(), today, us.getWeeklyGoalMinutes(),
                stats.totalMinutes(), thisWeek, lastWeek, goalPercent, stats.questionsIn(week),
                counts, reviewDue,
                tasks.list(today, today),
                last, netChange, trend,
                stats.dailyMinutes(week.start(), week.endExclusive()),
                stats.weeklyTrend(WEEKLY_TREND_SIZE),
                upcoming, nextKpss);
    }

    static int goalPercent(long minutes, int goalMinutes) {
        if (goalMinutes <= 0) return 0;
        return (int) Math.round(minutes * 100.0 / goalMinutes);
    }

    private static long count(List<TopicResponse> list, TopicStatus status) {
        return list.stream().filter(t -> t.status() == status).count();
    }
}
