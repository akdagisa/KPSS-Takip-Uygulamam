package com.kpssprep.backup;

import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.mockexam.NetCalculator;
import com.kpssprep.settings.SettingsService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/** Excel'de analiz için düz tablolar. Zamanlar kullanıcının saat diliminde yazılır. */
@Service
public class CsvExportService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NamedParameterJdbcTemplate jdbc;
    private final CurrentUserProvider currentUser;
    private final SettingsService settings;

    public CsvExportService(NamedParameterJdbcTemplate jdbc, CurrentUserProvider currentUser, SettingsService settings) {
        this.jdbc = jdbc;
        this.currentUser = currentUser;
        this.settings = settings;
    }

    public enum Dataset { SESSIONS, MOCK_EXAMS, TOPICS }

    @Transactional(readOnly = true)
    public String export(Dataset dataset) {
        var p = new MapSqlParameterSource("u", currentUser.userId());
        ZoneId zone = settings.zone();
        CsvWriter csv = new CsvWriter();
        switch (dataset) {
            case SESSIONS -> {
                csv.row(List.of("Başlangıç", "Bitiş", "Süre (dk)", "Mola (dk)", "Ders", "Konu", "Çalışma türü", "Kaynak",
                        "Çözülen soru", "Doğru", "Yanlış", "Boş", "Değerlendirme (1-5)", "Not"));
                jdbc.query("""
                        select s.*, sub.name as subject_name, t.name as topic_name from study_session s
                        left join subject sub on sub.id = s.subject_id left join topic t on t.id = s.topic_id
                        where s.user_id = :u and s.status = 'COMPLETED' order by s.started_at
                        """, p, rs -> {
                    csv.row(Arrays.asList(
                            rs.getTimestamp("started_at").toInstant().atZone(zone).format(DT),
                            rs.getTimestamp("ended_at").toInstant().atZone(zone).format(DT),
                            rs.getInt("duration_minutes"), rs.getInt("break_minutes"),
                            rs.getString("subject_name"), rs.getString("topic_name"), rs.getString("study_type"), rs.getString("source"),
                            rs.getObject("questions_solved"), rs.getObject("correct_count"), rs.getObject("wrong_count"),
                            rs.getObject("blank_count"), rs.getObject("self_rating"), rs.getString("notes")));
                });
            }
            case MOCK_EXAMS -> {
                csv.row(List.of("Deneme", "Tarih", "Sınav türü", "Kaç yanlış 1 doğru", "Ders", "Doğru", "Yanlış", "Boş", "Net"));
                jdbc.query("""
                        select e.name, e.exam_date, et.name as type_name, e.wrongs_per_correct, s.name as subject_name,
                               r.correct_count, r.wrong_count, r.blank_count
                        from mock_exam e join exam_type et on et.id = e.exam_type_id
                        join mock_exam_result r on r.mock_exam_id = e.id join subject s on s.id = r.subject_id
                        where e.user_id = :u order by e.exam_date, e.id, s.sort_order, s.name
                        """, p, rs -> {
                    var wpc = rs.getBigDecimal("wrongs_per_correct");
                    csv.row(Arrays.asList(rs.getString("name"), rs.getDate("exam_date").toLocalDate().toString(),
                            rs.getString("type_name"), wpc, rs.getString("subject_name"),
                            rs.getInt("correct_count"), rs.getInt("wrong_count"), rs.getInt("blank_count"),
                            NetCalculator.net(rs.getInt("correct_count"), rs.getInt("wrong_count"), wpc)));
                });
            }
            case TOPICS -> {
                csv.row(List.of("Ders", "Konu", "Durum", "Öncelik", "Tahmini (dk)", "Gerçekleşen (dk)", "Öğrenme seviyesi",
                        "Son tekrar", "Sonraki tekrar", "Not"));
                jdbc.query("""
                        select s.name as subject_name, t.*,
                               (select coalesce(sum(duration_minutes), 0) from study_session ss
                                where ss.topic_id = t.id and ss.status = 'COMPLETED') as actual
                        from topic t join subject s on s.id = t.subject_id where s.user_id = :u
                        order by s.sort_order, s.name, t.sort_order, t.name
                        """, p, rs -> {
                    csv.row(Arrays.asList(rs.getString("subject_name"), rs.getString("name"), rs.getString("status"),
                            rs.getString("priority"), rs.getObject("estimated_minutes"), rs.getLong("actual"),
                            rs.getObject("learning_level"), rs.getDate("last_reviewed_on"), rs.getDate("next_review_on"),
                            rs.getString("notes")));
                });
            }
        }
        return csv.build();
    }
}
