package com.kpssprep.backup;

import com.kpssprep.backup.BackupFile.CalendarEvent;
import com.kpssprep.backup.BackupFile.ExamResult;
import com.kpssprep.backup.BackupFile.ExamType;
import com.kpssprep.backup.BackupFile.Milestone;
import com.kpssprep.backup.BackupFile.MockExam;
import com.kpssprep.backup.BackupFile.Session;
import com.kpssprep.backup.BackupFile.Settings;
import com.kpssprep.backup.BackupFile.Subject;
import com.kpssprep.backup.BackupFile.Task;
import com.kpssprep.backup.BackupFile.Topic;
import com.kpssprep.backup.BackupFile.TopicReview;
import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Tam yedek alma ve geri yükleme. Tablolar arası toplu okuma/yazma olduğu için doğrudan SQL kullanılır.
 * Geri yükleme TEK transaction'dır: herhangi bir adım hata verirse mevcut veriye hiç dokunulmamış olur.
 */
@Service
public class BackupService {

    private final NamedParameterJdbcTemplate jdbc;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    public BackupService(NamedParameterJdbcTemplate jdbc, CurrentUserProvider currentUser, Clock clock) {
        this.jdbc = jdbc;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    public record ImportResult(Map<String, Integer> restored) {
    }

    // ================================================================== DIŞA AKTAR

    @Transactional(readOnly = true)
    public BackupFile export() {
        var p = new MapSqlParameterSource("u", currentUser.userId());

        Settings settings = jdbc.queryForObject(
                "select target_exam_year, weekly_goal_minutes, timezone, quote_categories from user_settings where user_id = :u", p,
                (rs, i) -> new Settings(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4)));

        List<Subject> subjects = jdbc.query(
                "select id, name, color, sort_order from subject where user_id = :u order by id", p,
                (rs, i) -> new Subject(rs.getLong("id"), rs.getString("name"), rs.getString("color"), rs.getInt("sort_order")));

        List<Topic> topics = jdbc.query("""
                select t.* from topic t join subject s on s.id = t.subject_id where s.user_id = :u order by t.id
                """, p, (rs, i) -> new Topic(rs.getLong("id"), rs.getLong("subject_id"), rs.getString("name"),
                rs.getString("status"), rs.getString("priority"), intOrNull(rs, "estimated_minutes"),
                intOrNull(rs, "learning_level"), date(rs, "last_reviewed_on"), date(rs, "next_review_on"),
                rs.getString("notes"), rs.getInt("sort_order"), rs.getInt("review_stage"), instant(rs, "completed_at")));

        List<TopicReview> reviews = jdbc.query("""
                select r.* from topic_review r join topic t on t.id = r.topic_id join subject s on s.id = t.subject_id
                where s.user_id = :u order by r.id
                """, p, (rs, i) -> new TopicReview(rs.getLong("topic_id"), date(rs, "reviewed_on"), rs.getInt("quality"),
                rs.getInt("stage_after"), date(rs, "next_review_on"), rs.getString("notes")));

        List<Task> tasks = jdbc.query("select * from study_task where user_id = :u order by id", p,
                (rs, i) -> new Task(rs.getLong("id"), longOrNull(rs, "subject_id"), longOrNull(rs, "topic_id"),
                        date(rs, "task_date"), time(rs, "start_time"), time(rs, "end_time"), rs.getInt("planned_minutes"),
                        rs.getString("study_type"), rs.getString("status"), longOrNull(rs, "carried_from_task_id"),
                        rs.getString("notes")));

        List<Session> sessions = jdbc.query("select * from study_session where user_id = :u order by started_at, id", p,
                (rs, i) -> new Session(longOrNull(rs, "subject_id"), longOrNull(rs, "topic_id"), longOrNull(rs, "task_id"),
                        instant(rs, "started_at"), instant(rs, "ended_at"), rs.getInt("break_minutes"),
                        rs.getString("study_type"), rs.getString("status"), rs.getString("source"),
                        intOrNull(rs, "questions_solved"), intOrNull(rs, "correct_count"), intOrNull(rs, "wrong_count"),
                        intOrNull(rs, "blank_count"), intOrNull(rs, "self_rating"), rs.getString("notes"),
                        rs.getObject("client_request_id", UUID.class)));

        List<ExamType> examTypes = jdbc.query("select * from exam_type where user_id = :u order by id", p,
                (rs, i) -> new ExamType(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("wrongs_per_correct"),
                        rs.getString("description")));

        Map<Long, List<ExamResult>> results = new HashMap<>();
        jdbc.query("""
                select r.* from mock_exam_result r join mock_exam e on e.id = r.mock_exam_id where e.user_id = :u order by r.id
                """, p, rs -> {
            results.computeIfAbsent(rs.getLong("mock_exam_id"), k -> new ArrayList<>()).add(new ExamResult(
                    rs.getLong("subject_id"), rs.getInt("correct_count"), rs.getInt("wrong_count"), rs.getInt("blank_count")));
        });
        Map<Long, List<Long>> weak = new HashMap<>();
        jdbc.query("""
                select w.* from mock_exam_weak_topic w join mock_exam e on e.id = w.mock_exam_id where e.user_id = :u
                order by w.mock_exam_id, w.topic_id
                """, p, rs -> {
            weak.computeIfAbsent(rs.getLong("mock_exam_id"), k -> new ArrayList<>()).add(rs.getLong("topic_id"));
        });
        List<MockExam> exams = jdbc.query("select * from mock_exam where user_id = :u order by id", p,
                (rs, i) -> new MockExam(rs.getLong("id"), rs.getLong("exam_type_id"), rs.getString("name"),
                        date(rs, "exam_date"), rs.getBigDecimal("wrongs_per_correct"), rs.getString("evaluation"),
                        results.getOrDefault(rs.getLong("id"), List.of()), weak.getOrDefault(rs.getLong("id"), List.of())));

        List<CalendarEvent> events = jdbc.query("select * from calendar_event where user_id = :u order by id", p,
                (rs, i) -> new CalendarEvent(rs.getString("title"), rs.getString("category"), date(rs, "start_date"),
                        date(rs, "end_date"), time(rs, "start_time"), rs.getString("description"), rs.getBoolean("is_official"),
                        rs.getString("source_url"), date(rs, "published_on"), rs.getString("verification_status"),
                        date(rs, "verified_on")));

        List<Milestone> milestones = jdbc.query("select * from milestone where user_id = :u order by id", p,
                (rs, i) -> new Milestone(rs.getString("title"), date(rs, "target_date"), rs.getString("description"),
                        date(rs, "completed_on")));

        List<BackupFile.Quote> quotes = jdbc.query(
                "select sort_order, category, text, source, is_builtin, active from quote where user_id = :u order by sort_order, id", p,
                (rs, i) -> new BackupFile.Quote(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getBoolean(5), rs.getBoolean(6)));

        String schema = jdbc.getJdbcTemplate().queryForObject(
                "select max(version) from flyway_schema_history where success", String.class);

        return new BackupFile(BackupFile.APP, BackupFile.FORMAT_VERSION, clock.instant(), schema, settings,
                subjects, topics, reviews, tasks, sessions, examTypes, exams, events, milestones, quotes);
    }

    // ================================================================== GERİ YÜKLE

    /**
     * Kullanıcının TÜM verisini yedektekiyle değiştirir. Tek transaction: yarıda kalırsa hiçbir şey değişmez.
     * Önce referans bütünlüğü doğrulanır, sonra silme + ekleme yapılır.
     */
    @Transactional
    public ImportResult restore(BackupFile f) {
        validate(f);
        long u = currentUser.userId();
        var p = new MapSqlParameterSource("u", u);

        // --- mevcut veriyi sil (bağımlılık sırasına göre; diğerleri CASCADE ile gider)
        for (String sql : List.of(
                "delete from study_session where user_id = :u",
                "delete from study_task where user_id = :u",
                "delete from mock_exam where user_id = :u",
                "delete from exam_type where user_id = :u",
                "delete from calendar_event where user_id = :u",
                "delete from milestone where user_id = :u",
                "delete from subject where user_id = :u")) {
            jdbc.update(sql, p);
        }

        Settings s = f.settings();
        jdbc.update("""
                update user_settings set target_exam_year = :y, weekly_goal_minutes = :g, timezone = :tz, updated_at = now()
                where user_id = :u
                """, new MapSqlParameterSource(p.getValues()).addValue("y", s.targetExamYear())
                .addValue("g", s.weeklyGoalMinutes()).addValue("tz", s.timezone()));
        if (s.quoteCategories() != null) {   // sürüm 1 yedeklerinde yok: mevcut ayar kalır
            jdbc.update("update user_settings set quote_categories = :c where user_id = :u",
                    new MapSqlParameterSource(p.getValues()).addValue("c", s.quoteCategories()));
        }

        Map<Long, Long> subjectIds = new HashMap<>();
        for (Subject x : f.subjects()) {
            subjectIds.put(x.id(), insert("""
                    insert into subject (user_id, name, color, sort_order) values (:u, :name, :color, :sort)
                    """, params(u).addValue("name", x.name()).addValue("color", x.color()).addValue("sort", x.sortOrder())));
        }

        Map<Long, Long> topicIds = new HashMap<>();
        for (Topic t : f.topics()) {
            topicIds.put(t.id(), insert("""
                    insert into topic (subject_id, name, status, priority, estimated_minutes, learning_level, last_reviewed_on,
                                       next_review_on, notes, sort_order, review_stage, completed_at)
                    values (:s, :name, :status, :priority, :est, :lvl, :lr, :nr, :notes, :sort, :stage, :done)
                    """, params(u).addValue("s", subjectIds.get(t.subjectId())).addValue("name", t.name())
                    .addValue("status", t.status()).addValue("priority", t.priority()).addValue("est", t.estimatedMinutes())
                    .addValue("lvl", t.learningLevel()).addValue("lr", t.lastReviewedOn()).addValue("nr", t.nextReviewOn())
                    .addValue("notes", t.notes()).addValue("sort", t.sortOrder()).addValue("stage", t.reviewStage())
                    .addValue("done", ts(t.completedAt()))));
        }

        for (TopicReview r : f.topicReviews()) {
            jdbc.update("""
                    insert into topic_review (topic_id, reviewed_on, quality, stage_after, next_review_on, notes)
                    values (:t, :on, :q, :st, :nx, :notes)
                    """, params(u).addValue("t", topicIds.get(r.topicId())).addValue("on", r.reviewedOn())
                    .addValue("q", r.quality()).addValue("st", r.stageAfter()).addValue("nx", r.nextReviewOn())
                    .addValue("notes", r.notes()));
        }

        // Görevler iki geçişte: önce hepsi eklenir, sonra "taşındığı görev" bağlantıları yeni id'lerle kurulur.
        Map<Long, Long> taskIds = new HashMap<>();
        for (Task t : f.tasks()) {
            taskIds.put(t.id(), insert("""
                    insert into study_task (user_id, subject_id, topic_id, task_date, start_time, end_time, planned_minutes,
                                            study_type, status, notes)
                    values (:u, :s, :t, :d, :st, :et, :pm, :type, :status, :notes)
                    """, params(u).addValue("s", mapped(subjectIds, t.subjectId())).addValue("t", mapped(topicIds, t.topicId()))
                    .addValue("d", t.taskDate()).addValue("st", t.startTime()).addValue("et", t.endTime())
                    .addValue("pm", t.plannedMinutes()).addValue("type", t.studyType()).addValue("status", t.status())
                    .addValue("notes", t.notes())));
        }
        for (Task t : f.tasks()) {
            if (t.carriedFromTaskId() != null) {
                jdbc.update("update study_task set carried_from_task_id = :c where id = :id",
                        new MapSqlParameterSource("c", taskIds.get(t.carriedFromTaskId())).addValue("id", taskIds.get(t.id())));
            }
        }

        for (Session x : f.sessions()) {
            jdbc.update("""
                    insert into study_session (user_id, subject_id, topic_id, task_id, started_at, ended_at, break_minutes,
                        study_type, status, source, questions_solved, correct_count, wrong_count, blank_count, self_rating,
                        notes, client_request_id)
                    values (:u, :s, :t, :k, :sa, :ea, :br, :type, :status, :src, :q, :c, :w, :b, :r, :notes, :rid)
                    """, params(u).addValue("s", mapped(subjectIds, x.subjectId())).addValue("t", mapped(topicIds, x.topicId()))
                    .addValue("k", mapped(taskIds, x.taskId())).addValue("sa", ts(x.startedAt())).addValue("ea", ts(x.endedAt()))
                    .addValue("br", x.breakMinutes()).addValue("type", x.studyType()).addValue("status", x.status())
                    .addValue("src", x.source()).addValue("q", x.questionsSolved()).addValue("c", x.correctCount())
                    .addValue("w", x.wrongCount()).addValue("b", x.blankCount()).addValue("r", x.selfRating())
                    .addValue("notes", x.notes()).addValue("rid", x.clientRequestId()));
        }

        Map<Long, Long> typeIds = new HashMap<>();
        for (ExamType t : f.examTypes()) {
            typeIds.put(t.id(), insert("""
                    insert into exam_type (user_id, name, wrongs_per_correct, description) values (:u, :name, :w, :d)
                    """, params(u).addValue("name", t.name()).addValue("w", t.wrongsPerCorrect()).addValue("d", t.description())));
        }
        for (MockExam e : f.mockExams()) {
            long id = insert("""
                    insert into mock_exam (user_id, exam_type_id, name, exam_date, wrongs_per_correct, evaluation)
                    values (:u, :t, :name, :d, :w, :ev)
                    """, params(u).addValue("t", typeIds.get(e.examTypeId())).addValue("name", e.name())
                    .addValue("d", e.examDate()).addValue("w", e.wrongsPerCorrect()).addValue("ev", e.evaluation()));
            for (ExamResult r : e.results()) {
                jdbc.update("""
                        insert into mock_exam_result (mock_exam_id, subject_id, correct_count, wrong_count, blank_count)
                        values (:e, :s, :c, :w, :b)
                        """, new MapSqlParameterSource("e", id).addValue("s", subjectIds.get(r.subjectId()))
                        .addValue("c", r.correctCount()).addValue("w", r.wrongCount()).addValue("b", r.blankCount()));
            }
            for (Long topic : e.weakTopicIds()) {
                jdbc.update("insert into mock_exam_weak_topic (mock_exam_id, topic_id) values (:e, :t)",
                        new MapSqlParameterSource("e", id).addValue("t", topicIds.get(topic)));
            }
        }

        for (CalendarEvent e : f.calendarEvents()) {
            jdbc.update("""
                    insert into calendar_event (user_id, title, category, start_date, end_date, start_time, description,
                        is_official, source_url, published_on, verification_status, verified_on)
                    values (:u, :title, :cat, :sd, :ed, :st, :desc, :off, :url, :pub, :vs, :von)
                    """, params(u).addValue("title", e.title()).addValue("cat", e.category()).addValue("sd", e.startDate())
                    .addValue("ed", e.endDate()).addValue("st", e.startTime()).addValue("desc", e.description())
                    .addValue("off", e.official()).addValue("url", e.sourceUrl()).addValue("pub", e.publishedOn())
                    .addValue("vs", e.verificationStatus()).addValue("von", e.verifiedOn()));
        }
        for (Milestone m : f.milestones()) {
            jdbc.update("""
                    insert into milestone (user_id, title, target_date, description, completed_on) values (:u, :t, :d, :desc, :c)
                    """, params(u).addValue("t", m.title()).addValue("d", m.targetDate()).addValue("desc", m.description())
                    .addValue("c", m.completedOn()));
        }

        if (f.quotes() != null) {   // sürüm 1 yedeklerinde yok: mevcut sözlere dokunulmaz
            jdbc.update("delete from quote where user_id = :u", p);
            for (BackupFile.Quote q : f.quotes()) {
                jdbc.update("""
                        insert into quote (user_id, sort_order, category, text, source, is_builtin, active)
                        values (:u, :o, :c, :t, :s, :b, :a)
                        """, params(u).addValue("o", q.sortOrder()).addValue("c", q.category()).addValue("t", q.text())
                        .addValue("s", q.source()).addValue("b", q.builtin()).addValue("a", q.active()));
            }
        }

        // Türkçede sayıdan sonra isim tekil kalır ("5 ders"), bu yüzden anahtarlar tekil.
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("ders", f.subjects().size());
        counts.put("konu", f.topics().size());
        counts.put("tekrar", f.topicReviews().size());
        counts.put("görev", f.tasks().size());
        counts.put("oturum", f.sessions().size());
        counts.put("sınav türü", f.examTypes().size());
        counts.put("deneme", f.mockExams().size());
        counts.put("takvim etkinliği", f.calendarEvents().size());
        counts.put("kilometre taşı", f.milestones().size());
        if (f.quotes() != null) {
            counts.put("söz", f.quotes().size());
        }
        return new ImportResult(counts);
    }

    /** Hiçbir şey silinmeden ÖNCE dosyanın kendi içinde tutarlı olduğu kontrol edilir. */
    static void validate(BackupFile f) {
        if (f == null || !BackupFile.APP.equals(f.app())) {
            throw new BusinessRuleException("Bu dosya bir KPSS Hazırlık yedeği değil.");
        }
        if (f.formatVersion() < BackupFile.OLDEST_SUPPORTED_VERSION || f.formatVersion() > BackupFile.FORMAT_VERSION) {
            throw new BusinessRuleException("Desteklenmeyen yedek sürümü: " + f.formatVersion());
        }
        if (f.settings() == null || Objects.isNull(f.subjects()) || Objects.isNull(f.topics()) || Objects.isNull(f.topicReviews())
                || Objects.isNull(f.tasks()) || Objects.isNull(f.sessions()) || Objects.isNull(f.examTypes())
                || Objects.isNull(f.mockExams()) || Objects.isNull(f.calendarEvents()) || Objects.isNull(f.milestones())) {
            throw new BusinessRuleException("Yedek dosyası eksik bölümler içeriyor.");
        }
        Set<Long> subjects = f.subjects().stream().map(Subject::id).collect(Collectors.toSet());
        Set<Long> topics = f.topics().stream().map(Topic::id).collect(Collectors.toSet());
        Set<Long> tasks = f.tasks().stream().map(Task::id).collect(Collectors.toSet());
        Set<Long> types = f.examTypes().stream().map(ExamType::id).collect(Collectors.toSet());
        require(f.topics().stream().allMatch(t -> subjects.contains(t.subjectId())), "bir konu olmayan bir derse bağlı");
        require(f.topicReviews().stream().allMatch(r -> topics.contains(r.topicId())), "bir tekrar olmayan bir konuya bağlı");
        require(f.tasks().stream().allMatch(t -> refOk(subjects, t.subjectId()) && refOk(topics, t.topicId())
                && refOk(tasks, t.carriedFromTaskId())), "bir görev olmayan bir kayda bağlı");
        require(f.sessions().stream().allMatch(s -> refOk(subjects, s.subjectId()) && refOk(topics, s.topicId())
                && refOk(tasks, s.taskId())), "bir oturum olmayan bir kayda bağlı");
        require(f.mockExams().stream().allMatch(e -> types.contains(e.examTypeId())
                && e.results().stream().allMatch(r -> subjects.contains(r.subjectId()))
                && e.weakTopicIds().stream().allMatch(topics::contains)), "bir deneme olmayan bir kayda bağlı");
        if (f.quotes() != null) {
            Set<String> categories = Set.of("AYET", "SOZ", "ATASOZU");
            require(f.quotes().stream().allMatch(q -> categories.contains(q.category())
                    && q.text() != null && !q.text().isBlank() && q.source() != null && !q.source().isBlank()),
                    "bir sözün türü, metni ya da kaynağı geçersiz");
        }
    }

    private static boolean refOk(Set<Long> ids, Long ref) {
        return ref == null || ids.contains(ref);
    }

    private static void require(boolean ok, String what) {
        if (!ok) throw new BusinessRuleException("Yedek dosyası tutarsız: " + what + ". Hiçbir veri değiştirilmedi.");
    }

    // ------------------------------------------------------------------ yardımcılar

    private long insert(String sql, MapSqlParameterSource params) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(sql, params, kh, new String[]{"id"});
        return Objects.requireNonNull(kh.getKey()).longValue();
    }

    private static MapSqlParameterSource params(long u) {
        return new MapSqlParameterSource("u", u);
    }

    private static Long mapped(Map<Long, Long> ids, Long old) {
        return old == null ? null : ids.get(old);
    }

    private static Timestamp ts(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }

    private static Integer intOrNull(ResultSet rs, String c) throws SQLException {
        return rs.getObject(c, Integer.class);
    }

    private static Long longOrNull(ResultSet rs, String c) throws SQLException {
        return rs.getObject(c, Long.class);
    }

    private static LocalDate date(ResultSet rs, String c) throws SQLException {
        return rs.getObject(c, LocalDate.class);
    }

    private static LocalTime time(ResultSet rs, String c) throws SQLException {
        return rs.getObject(c, LocalTime.class);
    }

    private static Instant instant(ResultSet rs, String c) throws SQLException {
        OffsetDateTime o = rs.getObject(c, OffsetDateTime.class);
        return o == null ? null : o.toInstant();
    }
}
