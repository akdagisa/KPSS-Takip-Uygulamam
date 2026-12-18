package com.kpssprep.analysis;

import com.kpssprep.analysis.AnalysisDtos.ReasonResponse;
import com.kpssprep.analysis.AnalysisDtos.Recommendation;
import com.kpssprep.analysis.AnalysisDtos.WeakTopicReport;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.settings.SettingsService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Eksik konu analizi. Bu modül bir "okuma modeli"dir: birçok tablodan veri birleştirir, hiçbir şey yazmaz.
 * Bu yüzden JPA entity'leri yerine doğrudan SQL (NamedParameterJdbcTemplate) kullanıyoruz:
 * birkaç toplu sorgu, N+1 riski yok, diğer modüllerin entity'lerine bağımlılık yok.
 */
@Service
public class WeakTopicService {

    static final int EXAMS_TO_CONSIDER = 3;
    static final int MAX_RECOMMENDATIONS = 20;

    private final NamedParameterJdbcTemplate jdbc;
    private final SettingsService settings;
    private final CurrentUserProvider currentUser;

    public WeakTopicService(NamedParameterJdbcTemplate jdbc, SettingsService settings, CurrentUserProvider currentUser) {
        this.jdbc = jdbc;
        this.settings = settings;
        this.currentUser = currentUser;
    }

    private record TopicRow(long id, String name, long subjectId, String subjectName, String subjectColor,
                            String status, Integer learningLevel, LocalDate nextReviewOn) {
    }

    @Transactional(readOnly = true)
    public WeakTopicReport analyze() {
        long userId = currentUser.userId();
        LocalDate today = settings.today();
        ZoneId zone = settings.zone();
        var p = new MapSqlParameterSource("userId", userId)
                .addValue("since", Timestamp.from(today.minusDays(30).atStartOfDay(zone).toInstant()));

        List<TopicRow> topics = jdbc.query("""
                select t.id, t.name, s.id as subject_id, s.name as subject_name, s.color, t.status, t.learning_level, t.next_review_on
                from topic t join subject s on s.id = t.subject_id
                where s.user_id = :userId
                """, p, (rs, i) -> new TopicRow(
                rs.getLong("id"), rs.getString("name"), rs.getLong("subject_id"), rs.getString("subject_name"),
                rs.getString("color"), rs.getString("status"), (Integer) rs.getObject("learning_level"),
                rs.getObject("next_review_on", LocalDate.class)));

        // Son çalışma zamanı (tüm zamanlar) ve son 30 gündeki doğru/yanlış, konu bazında.
        Map<Long, LocalDate> lastStudied = new HashMap<>();
        Map<Long, int[]> recentAnswers = new HashMap<>();
        jdbc.query("""
                select topic_id, max(ended_at) as last_end,
                       coalesce(sum(correct_count) filter (where started_at >= :since), 0) as c,
                       coalesce(sum(wrong_count)   filter (where started_at >= :since), 0) as w
                from study_session
                where user_id = :userId and status = 'COMPLETED' and topic_id is not null
                group by topic_id
                """, p, rs -> {
            long id = rs.getLong("topic_id");
            Timestamp last = rs.getTimestamp("last_end");
            if (last != null) lastStudied.put(id, last.toInstant().atZone(zone).toLocalDate());
            recentAnswers.put(id, new int[]{rs.getInt("c"), rs.getInt("w")});
        });

        // Son N denemede eksik konu işaretleri.
        List<Long> lastExams = jdbc.queryForList("""
                select id from mock_exam where user_id = :userId order by exam_date desc, id desc limit :n
                """, new MapSqlParameterSource(p.getValues()).addValue("n", EXAMS_TO_CONSIDER), Long.class);
        Map<Long, Integer> weakCounts = new HashMap<>();
        if (!lastExams.isEmpty()) {
            jdbc.query("""
                    select topic_id, count(*) as n from mock_exam_weak_topic where mock_exam_id in (:ids) group by topic_id
                    """, new MapSqlParameterSource("ids", lastExams),
                    rs -> { weakCounts.put(rs.getLong("topic_id"), rs.getInt("n")); });
        }

        List<Recommendation> recs = new ArrayList<>();
        for (TopicRow t : topics) {
            int[] ans = recentAnswers.getOrDefault(t.id(), new int[]{0, 0});
            WeakTopicScorer.Score score = WeakTopicScorer.score(new WeakTopicScorer.Signals(
                    t.status(), t.learningLevel(), t.nextReviewOn(), lastStudied.get(t.id()),
                    ans[0], ans[1], lastExams.size(), weakCounts.getOrDefault(t.id(), 0)), today);
            if (!score.flagged()) continue;
            recs.add(new Recommendation(t.id(), t.name(), t.subjectId(), t.subjectName(), t.subjectColor(), t.status(),
                    score.total(), summary(t, score),
                    score.reasons().stream().map(r -> new ReasonResponse(r.code().name(), r.text(), r.weight())).toList(),
                    score.dataNotes()));
        }
        recs.sort(Comparator.comparingInt(Recommendation::score).reversed().thenComparing(Recommendation::topicName));

        List<String> limitations = new ArrayList<>();
        if (lastExams.isEmpty()) limitations.add("Henüz deneme kaydı yok; deneme bazlı eksik tespiti yapılamıyor.");
        if (recentAnswers.isEmpty()) limitations.add("Konuya bağlı çalışma oturumu yok; doğru oranı ve son çalışma tarihi kullanılamıyor.");
        if (topics.isEmpty()) limitations.add("Henüz konu eklenmemiş.");

        return new WeakTopicReport(today, lastExams.size(), topics.size(),
                recs.stream().limit(MAX_RECOMMENDATIONS).collect(Collectors.toList()), limitations);
    }

    static String summary(TopicRow t, WeakTopicScorer.Score s) {
        String main = s.reasons().getFirst().text();
        String first = Character.toLowerCase(main.charAt(0)) + main.substring(1);
        return t.subjectName() + " - " + t.name() + ": " + first + ". Bu konuyu tekrar planına eklemeyi düşün.";
    }
}
