package com.kpssprep.cloud;

import com.kpssprep.backup.BackupFile;
import com.kpssprep.backup.BackupFile.Session;
import com.kpssprep.backup.BackupFile.Task;
import com.kpssprep.backup.BackupFile.Topic;
import com.kpssprep.backup.BackupFile.TopicReview;
import com.kpssprep.backup.BackupService;
import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

/**
 * Bu bilgisayardaki verinin tamamını başka bir (boş) PostgreSQL'e kopyalar. Kaynak yalnızca okunur, hiçbir şey silinmez.
 *
 * <p>Kopyalama yedekleme koduyla yapılır: dışa aktar → hedefe yükle → hedeften tekrar dışa aktar → iki dosyayı karşılaştır.
 * Karşılaştırma, yüklemeyle AYNI transaction içindedir; tek bir kayıt bile farklıysa hedefte hiçbir şey kalmaz.
 */
@Service
public class CloudMigration {

    /** alreadyThere=true: hedefte zaten birebir aynı veri vardı (ör. araç ikinci kez çalıştırıldı), yükleme yapılmadı. */
    public record Result(boolean alreadyThere, Map<String, Integer> counts) {
    }

    private record Login(String username, String hash) {
    }

    private final BackupService local;
    private final JdbcClient localJdbc;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    public CloudMigration(BackupService local, JdbcClient localJdbc, CurrentUserProvider currentUser, Clock clock) {
        this.local = local;
        this.localJdbc = localJdbc;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    public Result copyTo(DataSource target) {
        Flyway.configure().dataSource(target).load().migrate(); // tabloları kurar; kuruluysa bir şey yapmaz

        BackupFile source = local.export();
        BackupFile expected = comparable(source);
        BackupService remote = new BackupService(new NamedParameterJdbcTemplate(target), currentUser, clock);
        Result result = new TransactionTemplate(new DataSourceTransactionManager(target)).execute(tx -> {
            BackupFile before = remote.export();
            boolean same = comparable(before).equals(expected);
            if (!same) {
                if (hasRecords(before)) {
                    throw new BusinessRuleException("Bulut veritabanında bu bilgisayardakinden farklı kayıtlar var. Üzerine yazmamak için durdum.");
                }
                remote.restore(source);
                requireSame(expected, remote.export());
            }
            copyLogin(JdbcClient.create(target));
            return new Result(same, counts(source));
        });
        requireSame(expected, remote.export()); // yazılanı yeni bir bağlantıyla bir kez daha oku
        return result;
    }

    /** Kullanıcı adı ve şifre ÖZETİ taşınır; aynı bilgilerle giriş yapılmaya devam edilir. */
    private void copyLogin(JdbcClient target) {
        long id = currentUser.userId();
        Login login = localJdbc.sql("select username, password_hash as hash from app_user where id = :id")
                .param("id", id).query(Login.class).single();
        target.sql("update app_user set username = :u, password_hash = :h where id = :id")
                .param("u", login.username()).param("h", login.hash()).param("id", id).update();
    }

    private static void requireSame(BackupFile expected, BackupFile actual) {
        if (!comparable(actual).equals(expected)) {
            throw new BusinessRuleException("Buluttaki kopya bu bilgisayardakiyle aynı çıkmadı. Geçiş yapılmadı.");
        }
    }

    /** Yeni kurulmuş veritabanında sınav türleri ve hazır sözler bulunur; onlar "kayıt" sayılmaz. */
    private static boolean hasRecords(BackupFile f) {
        return !(f.subjects().isEmpty() && f.tasks().isEmpty() && f.sessions().isEmpty() && f.mockExams().isEmpty()
                && f.calendarEvents().isEmpty() && f.milestones().isEmpty());
    }

    private static Map<String, Integer> counts(BackupFile f) {
        Map<String, Integer> c = new java.util.LinkedHashMap<>();
        c.put("ders", f.subjects().size());
        c.put("konu", f.topics().size());
        c.put("görev", f.tasks().size());
        c.put("çalışma oturumu", f.sessions().size());
        c.put("deneme", f.mockExams().size());
        c.put("takvim etkinliği", f.calendarEvents().size());
        return c;
    }

    /**
     * Veritabanı her kayda kendi numarasını (id) verdiği için iki kopyada id'ler farklı olabilir. Burada id'ler
     * "listede kaçıncı" bilgisine çevrilir: bağlantılar (hangi konu hangi derste) korunur ve iki dosya karşılaştırılabilir.
     */
    static BackupFile comparable(BackupFile f) {
        Map<Long, Long> s = positions(f.subjects(), BackupFile.Subject::id);
        Map<Long, Long> t = positions(f.topics(), Topic::id);
        Map<Long, Long> k = positions(f.tasks(), Task::id);
        Map<Long, Long> e = positions(f.examTypes(), BackupFile.ExamType::id);
        Map<Long, Long> m = positions(f.mockExams(), BackupFile.MockExam::id);
        return new BackupFile(f.app(), f.formatVersion(), null, f.schemaVersion(), f.settings(),
                f.subjects().stream().map(x -> new BackupFile.Subject(s.get(x.id()), x.name(), x.color(), x.sortOrder())).toList(),
                f.topics().stream().map(x -> new Topic(t.get(x.id()), s.get(x.subjectId()), x.name(), x.status(), x.priority(),
                        x.estimatedMinutes(), x.learningLevel(), x.lastReviewedOn(), x.nextReviewOn(), x.notes(), x.sortOrder(),
                        x.reviewStage(), x.completedAt())).toList(),
                f.topicReviews().stream().map(x -> new TopicReview(t.get(x.topicId()), x.reviewedOn(), x.quality(), x.stageAfter(),
                        x.nextReviewOn(), x.notes())).toList(),
                f.tasks().stream().map(x -> new Task(k.get(x.id()), s.get(x.subjectId()), t.get(x.topicId()), x.taskDate(),
                        x.startTime(), x.endTime(), x.plannedMinutes(), x.studyType(), x.status(), k.get(x.carriedFromTaskId()),
                        x.notes())).toList(),
                f.sessions().stream().map(x -> new Session(s.get(x.subjectId()), t.get(x.topicId()), k.get(x.taskId()), x.startedAt(),
                        x.endedAt(), x.breakMinutes(), x.studyType(), x.status(), x.source(), x.questionsSolved(), x.correctCount(),
                        x.wrongCount(), x.blankCount(), x.selfRating(), x.notes(), x.clientRequestId())).toList(),
                f.examTypes().stream().map(x -> new BackupFile.ExamType(e.get(x.id()), x.name(), x.wrongsPerCorrect(), x.description())).toList(),
                f.mockExams().stream().map(x -> new BackupFile.MockExam(m.get(x.id()), e.get(x.examTypeId()), x.name(), x.examDate(),
                        x.wrongsPerCorrect(), x.evaluation(),
                        x.results().stream().map(r -> new BackupFile.ExamResult(s.get(r.subjectId()), r.correctCount(), r.wrongCount(), r.blankCount())).toList(),
                        x.weakTopicIds().stream().map(t::get).toList())).toList(),
                f.calendarEvents(), f.milestones(), f.quotes());
    }

    private static <T> Map<Long, Long> positions(List<T> items, ToLongFunction<T> id) {
        Map<Long, Long> map = new HashMap<>();
        for (T item : items) map.put(id.applyAsLong(item), (long) map.size());
        return map;
    }
}
