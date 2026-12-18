package com.kpssprep.dashboard;

import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.WeekRange;
import com.kpssprep.dashboard.DashboardDtos.DayPoint;
import com.kpssprep.dashboard.DashboardDtos.WeekPoint;
import com.kpssprep.session.SessionStatus;
import com.kpssprep.session.StudySession;
import com.kpssprep.session.StudySessionRepository;
import com.kpssprep.settings.SettingsService;
import com.kpssprep.settings.UserSettings;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Süre analizleri. Kural: bir oturum, BAŞLADIĞI günün (kullanıcının saat dilimine göre) süresine yazılır.
 * Gece yarısını geçen oturumlar bölünmez — basitlik için bilinçli bir tercih.
 */
@Service
public class StudyStatsService {

    private final StudySessionRepository sessions;
    private final SettingsService settings;
    private final CurrentUserProvider currentUser;

    public StudyStatsService(StudySessionRepository sessions, SettingsService settings, CurrentUserProvider currentUser) {
        this.sessions = sessions;
        this.settings = settings;
        this.currentUser = currentUser;
    }

    /** [from, toExclusive) aralığındaki her gün için dakika (boş günler 0). */
    @Transactional(readOnly = true)
    public List<DayPoint> dailyMinutes(LocalDate from, LocalDate toExclusive) {
        ZoneId zone = settings.zone();
        Map<LocalDate, Long> byDay = new TreeMap<>();
        for (LocalDate d = from; d.isBefore(toExclusive); d = d.plusDays(1)) {
            byDay.put(d, 0L);
        }
        for (StudySession s : completedBetween(from, toExclusive, zone)) {
            LocalDate day = s.getStartedAt().atZone(zone).toLocalDate();
            byDay.merge(day, (long) nz(s.getDurationMinutes()), Long::sum);
        }
        return byDay.entrySet().stream().map(e -> new DayPoint(e.getKey(), e.getValue())).toList();
    }

    @Transactional(readOnly = true)
    public long minutesIn(WeekRange week) {
        return dailyMinutes(week.start(), week.endExclusive()).stream().mapToLong(DayPoint::minutes).sum();
    }

    @Transactional(readOnly = true)
    public long questionsIn(WeekRange week) {
        return completedBetween(week.start(), week.endExclusive(), settings.zone()).stream()
                .mapToLong(s -> nz(s.getQuestionsSolved()))
                .sum();
    }

    /** Son N hafta (bu hafta dahil), eskiden yeniye. */
    @Transactional(readOnly = true)
    public List<WeekPoint> weeklyTrend(int weeks) {
        UserSettings us = settings.load();
        WeekRange current = WeekRange.containing(settings.today());
        WeekRange first = current;
        for (int i = 1; i < weeks; i++) first = first.previous();

        Map<LocalDate, Long> byWeek = new TreeMap<>();
        for (DayPoint p : dailyMinutes(first.start(), current.endExclusive())) {
            byWeek.merge(WeekRange.containing(p.date()).start(), p.minutes(), Long::sum);
        }
        List<WeekPoint> result = new ArrayList<>();
        byWeek.forEach((start, minutes) -> result.add(new WeekPoint(start, minutes, us.getWeeklyGoalMinutes())));
        return result;
    }

    @Transactional(readOnly = true)
    public long totalMinutes() {
        return sessions.totalCompletedMinutes(currentUser.userId());
    }

    private List<StudySession> completedBetween(LocalDate from, LocalDate toExclusive, ZoneId zone) {
        return sessions.findByUserIdAndStatusAndStartedAtGreaterThanEqualAndStartedAtLessThan(
                currentUser.userId(), SessionStatus.COMPLETED,
                from.atStartOfDay(zone).toInstant(), toExclusive.atStartOfDay(zone).toInstant());
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
