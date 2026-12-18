package com.kpssprep.report;

import com.kpssprep.analysis.WeakTopicService;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.WeekRange;
import com.kpssprep.mockexam.NetCalculator;
import com.kpssprep.report.ReportDtos.BreakdownPoint;
import com.kpssprep.report.ReportDtos.CompletedTopic;
import com.kpssprep.report.ReportDtos.ExamSummary;
import com.kpssprep.report.ReportDtos.Kind;
import com.kpssprep.report.ReportDtos.PeriodReport;
import com.kpssprep.report.ReportDtos.SubjectStat;
import com.kpssprep.settings.SettingsService;
import com.kpssprep.settings.UserSettings;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Haftalık / aylık performans raporu. "Otomatik": elle girdi gerektirmez, kayıtlardan anlık hesaplanır;
 * bu yüzden geçmiş bir kaydı düzeltirsen raporlar da tutarlı biçimde güncellenir.
 * Okuma modeli olduğu için doğrudan SQL kullanır (bkz. WeakTopicService).
 */
@Service
public class ReportService {

    private static final Locale TR = Locale.forLanguageTag("tr-TR");

    private final NamedParameterJdbcTemplate jdbc;
    private final SettingsService settings;
    private final CurrentUserProvider currentUser;
    private final WeakTopicService weakTopics;

    public ReportService(NamedParameterJdbcTemplate jdbc, SettingsService settings,
                         CurrentUserProvider currentUser, WeakTopicService weakTopics) {
        this.jdbc = jdbc;
        this.settings = settings;
        this.currentUser = currentUser;
        this.weakTopics = weakTopics;
    }

    @Transactional(readOnly = true)
    public PeriodReport weekly(LocalDate anyDayInWeek) {
        WeekRange w = WeekRange.containing(anyDayInWeek != null ? anyDayInWeek : settings.today());
        String title = w.start().getDayOfMonth() + " " + monthName(w.start()) + " – "
                + w.endExclusive().minusDays(1).getDayOfMonth() + " " + monthName(w.endExclusive().minusDays(1)) + " haftası";
        return build(Kind.WEEKLY, title, w.start(), w.endExclusive(), w.previous().start(), w.start());
    }

    @Transactional(readOnly = true)
    public PeriodReport monthly(YearMonth month) {
        YearMonth m = month != null ? month : YearMonth.from(settings.today());
        String title = capitalize(m.getMonth().getDisplayName(TextStyle.FULL, TR)) + " " + m.getYear();
        return build(Kind.MONTHLY, title, m.atDay(1), m.plusMonths(1).atDay(1), m.minusMonths(1).atDay(1), m.atDay(1));
    }

    private PeriodReport build(Kind kind, String title, LocalDate from, LocalDate to, LocalDate prevFrom, LocalDate prevTo) {
        long userId = currentUser.userId();
        ZoneId zone = settings.zone();
        UserSettings us = settings.load();
        LocalDate today = settings.today();
        boolean inProgress = !today.isBefore(from) && today.isBefore(to);
        long days = ChronoUnit.DAYS.between(from, to);
        int goal = (int) Math.round(us.getWeeklyGoalMinutes() * days / 7.0);

        var p = params(userId, zone, from, to, prevFrom, prevTo);

        // --- ders bazında süre ve soru istatistikleri (bu dönem + önceki dönem tek sorguda)
        List<SubjectStat> subjects = jdbc.query("""
                select s.subject_id, coalesce(sub.name, 'Ders seçilmemiş') as name, coalesce(sub.color, '#94a3b8') as color,
                  coalesce(sum(s.duration_minutes) filter (where s.started_at >= :from and s.started_at < :to), 0) as m,
                  coalesce(sum(s.duration_minutes) filter (where s.started_at >= :pfrom and s.started_at < :pto), 0) as pm,
                  coalesce(sum(s.correct_count) filter (where s.started_at >= :from and s.started_at < :to), 0) as c,
                  coalesce(sum(s.wrong_count)   filter (where s.started_at >= :from and s.started_at < :to), 0) as w,
                  coalesce(sum(s.correct_count) filter (where s.started_at >= :pfrom and s.started_at < :pto), 0) as pc,
                  coalesce(sum(s.wrong_count)   filter (where s.started_at >= :pfrom and s.started_at < :pto), 0) as pw
                from study_session s left join subject sub on sub.id = s.subject_id
                where s.user_id = :userId and s.status = 'COMPLETED' and s.started_at >= :pfrom and s.started_at < :to
                group by s.subject_id, sub.name, sub.color, sub.sort_order
                order by m desc, sub.sort_order, name
                """, p, (rs, i) -> new SubjectStat((Long) rs.getObject("subject_id"), rs.getString("name"), rs.getString("color"),
                rs.getLong("m"), rs.getLong("pm"), rs.getInt("c"), rs.getInt("w"), rs.getInt("pc"), rs.getInt("pw")));

        long actual = subjects.stream().mapToLong(SubjectStat::minutes).sum();
        long previous = subjects.stream().mapToLong(SubjectStat::previousMinutes).sum();
        int correct = subjects.stream().mapToInt(SubjectStat::correct).sum();
        int wrong = subjects.stream().mapToInt(SubjectStat::wrong).sum();
        int prevCorrect = subjects.stream().mapToInt(SubjectStat::previousCorrect).sum();
        int prevWrong = subjects.stream().mapToInt(SubjectStat::previousWrong).sum();
        Integer questions = jdbc.queryForObject("""
                select coalesce(sum(questions_solved), 0) from study_session
                where user_id = :userId and status = 'COMPLETED' and started_at >= :from and started_at < :to
                """, p, Integer.class);

        // --- dönem içi kırılım: haftalıkta gün gün, aylıkta hafta hafta
        Map<LocalDate, Long> byDay = new HashMap<>();
        jdbc.query("""
                select started_at, duration_minutes from study_session
                where user_id = :userId and status = 'COMPLETED' and started_at >= :from and started_at < :to
                """, p, rs -> {
            LocalDate d = rs.getTimestamp("started_at").toInstant().atZone(zone).toLocalDate();
            byDay.merge(d, (long) rs.getInt("duration_minutes"), Long::sum);
        });
        List<BreakdownPoint> breakdown = new ArrayList<>();
        if (kind == Kind.WEEKLY) {
            for (LocalDate d = from; d.isBefore(to); d = d.plusDays(1)) {
                breakdown.add(new BreakdownPoint(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, TR), d, byDay.getOrDefault(d, 0L)));
            }
        } else {
            Map<LocalDate, Long> byWeek = new LinkedHashMap<>();
            for (LocalDate d = from; d.isBefore(to); d = d.plusDays(1)) {
                byWeek.merge(WeekRange.containing(d).start(), byDay.getOrDefault(d, 0L), Long::sum);
            }
            byWeek.forEach((ws, m) -> breakdown.add(new BreakdownPoint(ws.getDayOfMonth() + " " + monthName(ws).substring(0, 3), ws, m)));
        }

        // --- plan uyumu
        Map<String, Object> tasks = jdbc.queryForMap("""
                select count(*) filter (where status <> 'CARRIED_OVER') as planned,
                       count(*) filter (where status = 'DONE') as done,
                       count(*) filter (where status = 'SKIPPED') as skipped,
                       coalesce(sum(planned_minutes) filter (where status <> 'CARRIED_OVER'), 0) as pmin
                from study_task where user_id = :userId and task_date >= :fromDate and task_date < :toDate
                """, p);

        // --- tamamlanan konular, tekrarlar
        List<CompletedTopic> completed = jdbc.query("""
                select t.id, t.name, s.name as subject_name, t.completed_at
                from topic t join subject s on s.id = t.subject_id
                where s.user_id = :userId and t.completed_at >= :from and t.completed_at < :to
                order by t.completed_at
                """, p, (rs, i) -> new CompletedTopic(rs.getLong("id"), rs.getString("name"), rs.getString("subject_name"),
                rs.getTimestamp("completed_at").toInstant().atZone(zone).toLocalDate()));
        Integer reviews = jdbc.queryForObject("""
                select count(*) from topic_review r join topic t on t.id = r.topic_id join subject s on s.id = t.subject_id
                where s.user_id = :userId and r.reviewed_on >= :fromDate and r.reviewed_on < :toDate
                """, p, Integer.class);
        Integer unknownCompletion = jdbc.queryForObject("""
                select count(*) from topic t join subject s on s.id = t.subject_id
                where s.user_id = :userId and t.status in ('COMPLETED', 'NEEDS_REVISION') and t.completed_at is null
                """, p, Integer.class);

        // --- denemeler: dönemdekiler + her birinin bir öncekine göre net farkı
        List<ExamRow> allExams = jdbc.query("""
                select e.id, e.name, e.exam_date, e.wrongs_per_correct,
                       coalesce(sum(r.correct_count), 0) as c, coalesce(sum(r.wrong_count), 0) as w
                from mock_exam e left join mock_exam_result r on r.mock_exam_id = e.id
                where e.user_id = :userId and e.exam_date < :toDate
                group by e.id order by e.exam_date, e.id
                """, p, (rs, i) -> new ExamRow(rs.getLong("id"), rs.getString("name"), rs.getObject("exam_date", LocalDate.class),
                NetCalculator.net(rs.getInt("c"), rs.getInt("w"), rs.getBigDecimal("wrongs_per_correct"))));
        List<ExamSummary> exams = new ArrayList<>();
        Long lastInPeriod = null, beforeIt = null;
        for (int i = 0; i < allExams.size(); i++) {
            ExamRow e = allExams.get(i);
            if (e.date().isBefore(from)) continue;
            BigDecimal change = i > 0 ? e.net().subtract(allExams.get(i - 1).net()) : null;
            exams.add(new ExamSummary(e.id(), e.name(), e.date(), e.net(), change));
            lastInPeriod = e.id();
            beforeIt = i > 0 ? allExams.get(i - 1).id() : null;
        }
        Map<String, BigDecimal> subjectNetChange = lastInPeriod != null && beforeIt != null
                ? subjectNetChange(lastInPeriod, beforeIt) : Map.of();

        // --- yorumlar
        ReportInsights.Trends trends = ReportInsights.trends(subjects, subjectNetChange);
        List<String> idle = jdbc.queryForList("""
                select distinct s.name from subject s join topic t on t.subject_id = s.id
                where s.user_id = :userId and t.status = 'IN_PROGRESS'
                  and not exists (select 1 from study_session ss where ss.subject_id = s.id and ss.status = 'COMPLETED'
                                  and ss.started_at >= :from and ss.started_at < :to)
                order by s.name
                """, p, String.class);
        Integer overdue = jdbc.queryForObject("""
                select count(*) from topic t join subject s on s.id = t.subject_id
                where s.user_id = :userId and t.next_review_on < :today
                """, new MapSqlParameterSource(p.getValues()).addValue("today", today), Integer.class);
        List<String> priority = weakTopics.analyze().recommendations().stream().limit(3)
                .map(r -> r.subjectName() + " - " + r.topicName()).toList();

        int goalPercent = goal == 0 ? 0 : (int) Math.round(actual * 100.0 / goal);
        int planned = ((Number) tasks.get("planned")).intValue();
        int skipped = ((Number) tasks.get("skipped")).intValue();
        List<String> suggestions = ReportInsights.suggestions(goalPercent, us.getWeeklyGoalMinutes(), planned, skipped,
                idle, priority, overdue == null ? 0 : overdue, trends.declining(), inProgress);

        List<String> notes = new ArrayList<>(trends.notes());
        if (inProgress) notes.add(0, "Dönem henüz bitmedi; rapor bugüne kadarki verileri gösterir.");
        if (unknownCompletion != null && unknownCompletion > 0) {
            notes.add(unknownCompletion + " tamamlanmış konunun tamamlanma tarihi bilinmiyor (tarih takibi eklenmeden önce tamamlanmış); bu konular rapora dahil edilmedi.");
        }
        if (ReportInsights.accuracy(correct, wrong) == null && correct + wrong > 0) {
            notes.add("Genel doğru oranı için yeterli veri yok (" + (correct + wrong) + " soru, en az " + ReportInsights.MIN_ANSWERS + " gerekli).");
        }

        return new PeriodReport(kind, title, from, to.minusDays(1), inProgress,
                goal, actual, previous, goalPercent, breakdown,
                planned, ((Number) tasks.get("done")).intValue(), skipped, ((Number) tasks.get("pmin")).longValue(),
                questions == null ? 0 : questions, correct, wrong,
                ReportInsights.accuracy(correct, wrong), ReportInsights.accuracy(prevCorrect, prevWrong),
                subjects, completed, reviews == null ? 0 : reviews, exams,
                trends.improving(), trends.declining(), suggestions, notes);
    }

    private record ExamRow(long id, String name, LocalDate date, BigDecimal net) {
    }

    /** İki deneme arasında ders bazında net farkı (sadece iki denemede de olan dersler). */
    private Map<String, BigDecimal> subjectNetChange(long examId, long previousExamId) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        jdbc.query("""
                select s.name,
                       a.correct_count ac, a.wrong_count aw, ea.wrongs_per_correct awpc,
                       b.correct_count bc, b.wrong_count bw, eb.wrongs_per_correct bwpc
                from mock_exam_result a
                join mock_exam ea on ea.id = a.mock_exam_id
                join mock_exam_result b on b.subject_id = a.subject_id and b.mock_exam_id = :prev
                join mock_exam eb on eb.id = b.mock_exam_id
                join subject s on s.id = a.subject_id
                where a.mock_exam_id = :cur
                order by s.sort_order, s.name
                """, new MapSqlParameterSource("cur", examId).addValue("prev", previousExamId), rs -> {
            BigDecimal now = NetCalculator.net(rs.getInt("ac"), rs.getInt("aw"), rs.getBigDecimal("awpc"));
            BigDecimal before = NetCalculator.net(rs.getInt("bc"), rs.getInt("bw"), rs.getBigDecimal("bwpc"));
            result.put(rs.getString("name"), now.subtract(before));
        });
        return result;
    }

    private static MapSqlParameterSource params(long userId, ZoneId zone, LocalDate from, LocalDate to,
                                                LocalDate prevFrom, LocalDate prevTo) {
        return new MapSqlParameterSource("userId", userId)
                .addValue("from", ts(from, zone)).addValue("to", ts(to, zone))
                .addValue("pfrom", ts(prevFrom, zone)).addValue("pto", ts(prevTo, zone))
                .addValue("fromDate", from).addValue("toDate", to);
    }

    private static Timestamp ts(LocalDate d, ZoneId zone) {
        return Timestamp.from(d.atStartOfDay(zone).toInstant());
    }

    private static String monthName(LocalDate d) {
        return d.getMonth().getDisplayName(TextStyle.FULL, TR);
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(TR) + s.substring(1);
    }
}
