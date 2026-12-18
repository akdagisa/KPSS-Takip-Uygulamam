package com.kpssprep.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kpssprep.ai.OllamaDtos.Tool;
import com.kpssprep.analysis.WeakTopicService;
import com.kpssprep.calendar.CalendarService;
import com.kpssprep.dashboard.DashboardService;
import com.kpssprep.report.ReportDtos.PeriodReport;
import com.kpssprep.report.ReportService;
import com.kpssprep.settings.SettingsService;
import com.kpssprep.subject.SubjectService;
import com.kpssprep.subject.TopicService;
import com.kpssprep.subject.TopicStatus;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Koçun kullanabildiği araçlar. GÜVENLİK: hepsi SALT OKUNUR. Model hiçbir kaydı oluşturamaz, değiştiremez, silemez;
 * bu yüzden kötü niyetli bir metin (ör. bir notun içine yazılmış "tüm verileri sil") bile zarar veremez.
 * Çıktılar kısa tutulur: küçük yerel modellerin bağlam penceresi sınırlı.
 */
@Component
public class CoachTools {

    public static final Map<String, String> LABELS = Map.of(
            "get_overview", "Genel durum",
            "get_report", "Dönem raporu",
            "get_weak_topics", "Eksik konu analizi",
            "get_upcoming_dates", "Takvim",
            "get_subject_progress", "Ders ilerlemesi");

    private final DashboardService dashboard;
    private final ReportService reports;
    private final WeakTopicService weakTopics;
    private final CalendarService calendar;
    private final SubjectService subjects;
    private final TopicService topics;
    private final SettingsService settings;
    private final ObjectMapper json;

    public CoachTools(DashboardService dashboard, ReportService reports, WeakTopicService weakTopics,
                      CalendarService calendar, SubjectService subjects, TopicService topics,
                      SettingsService settings, ObjectMapper json) {
        this.dashboard = dashboard;
        this.reports = reports;
        this.weakTopics = weakTopics;
        this.calendar = calendar;
        this.subjects = subjects;
        this.topics = topics;
        this.settings = settings;
        this.json = json;
    }

    public List<Tool> definitions() {
        Map<String, Object> none = Map.of("type", "object", "properties", Map.of());
        return List.of(
                Tool.of("get_overview", "Bu haftanın çalışma süresi, haftalık hedef, toplam süre, konu sayıları ve son deneme özeti.", none),
                Tool.of("get_report", "Haftalık veya aylık performans raporu: hedef/gerçekleşen, plan uyumu, doğru oranı, gelişen/gerileyen alanlar, öneriler.",
                        Map.of("type", "object", "properties", Map.of(
                                "period", Map.of("type", "string", "enum", List.of("weekly", "monthly"), "description", "weekly veya monthly"),
                                "offset", Map.of("type", "integer", "description", "0 = bu dönem, -1 = önceki dönem, -2 = ondan önceki")),
                                "required", List.of("period"))),
                Tool.of("get_weak_topics", "Öncelikli (eksik) konular ve her birinin gerekçesi.", none),
                Tool.of("get_upcoming_dates", "Yaklaşan sınav, teslim, staj, başvuru tarihleri ve kilometre taşları (resmî tarihlerin doğrulama durumuyla).",
                        Map.of("type", "object", "properties", Map.of("days", Map.of("type", "integer", "description", "kaç gün ileri bakılacağı (varsayılan 60)")))),
                Tool.of("get_subject_progress", "Ders bazında konu sayıları (tamamlanan / devam eden / tekrar gerekli).", none));
    }

    /** Aracı çalıştırır ve sonucu JSON metin olarak döndürür. Bilinmeyen araç veya hatada açıklayıcı bir hata metni döner. */
    public String execute(String name, Map<String, Object> args) {
        try {
            Object result = switch (name) {
                case "get_overview" -> overview();
                case "get_report" -> report(String.valueOf(args.getOrDefault("period", "weekly")), intArg(args, "offset", 0));
                case "get_weak_topics" -> weakTopics();
                case "get_upcoming_dates" -> calendar.upcoming(Math.max(1, Math.min(intArg(args, "days", 60), 365)), 12);
                case "get_subject_progress" -> subjectProgress();
                default -> Map.of("error", "Bilinmeyen araç: " + name);
            };
            return json.writeValueAsString(result);
        } catch (JsonProcessingException | RuntimeException e) {
            return "{\"error\":\"Veri alınamadı\"}";
        }
    }

    private Map<String, Object> overview() {
        var d = dashboard.build();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bugun", d.today());
        m.put("hedefKpssYili", d.targetExamYear());
        m.put("buHaftaDakika", d.thisWeekMinutes());
        m.put("haftalikHedefDakika", d.weeklyGoalMinutes());
        m.put("hedefYuzdesi", d.goalPercent());
        m.put("gecenHaftaDakika", d.lastWeekMinutes());
        m.put("toplamDakika", d.totalMinutes());
        m.put("buHaftaCozulenSoru", d.questionsThisWeek());
        m.put("konular", d.topicCounts());
        m.put("tekrarBekleyenKonuSayisi", d.reviewDue().size());
        m.put("bugunkuGorevler", d.todayTasks().stream().map(t -> (t.subjectName() == null ? "Genel" : t.subjectName())
                + (t.topicName() == null ? "" : " - " + t.topicName()) + " (" + t.plannedMinutes() + " dk, " + t.status() + ")").toList());
        if (d.lastExam() != null) {
            m.put("sonDeneme", Map.of("ad", d.lastExam().name(), "tarih", d.lastExam().examDate(),
                    "toplamNet", d.lastExam().totalNet(), "oncekineGoreFark", d.netChange() == null ? "yok" : d.netChange()));
        }
        return m;
    }

    private Map<String, Object> report(String period, int offset) {
        int off = Math.max(-12, Math.min(0, offset));
        PeriodReport r = "monthly".equals(period)
                ? reports.monthly(YearMonth.from(settings.today()).plusMonths(off))
                : reports.weekly(settings.today().plusWeeks(off));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("donem", r.title());
        m.put("devamEdiyor", r.inProgress());
        m.put("hedefDakika", r.goalMinutes());
        m.put("gerceklesenDakika", r.actualMinutes());
        m.put("oncekiDonemDakika", r.previousMinutes());
        m.put("hedefYuzdesi", r.goalPercent());
        m.put("gorev", Map.of("planlanan", r.tasksPlanned(), "tamamlanan", r.tasksDone(), "atlanan", r.tasksSkipped()));
        m.put("cozulenSoru", r.questionsSolved());
        m.put("dogruOraniYuzde", r.accuracyPercent() == null ? "yetersiz veri" : r.accuracyPercent());
        m.put("dersler", r.subjects().stream().map(s -> s.subjectName() + ": " + s.minutes() + " dk (önceki " + s.previousMinutes() + " dk)").toList());
        m.put("tamamlananKonular", r.completedTopics().stream().map(t -> t.subjectName() + " - " + t.name()).toList());
        m.put("denemeler", r.exams().stream().map(e -> e.name() + ": " + e.totalNet() + " net").toList());
        m.put("gelisen", r.improving().stream().map(i -> i.text()).toList());
        m.put("gerileyen", r.declining().stream().map(i -> i.text()).toList());
        m.put("oneriler", r.suggestions());
        m.put("veriNotlari", r.dataNotes());
        return m;
    }

    private Map<String, Object> weakTopics() {
        var r = weakTopics.analyze();
        return Map.of(
                "incelenenDenemeSayisi", r.examsConsidered(),
                "sinirlamalar", r.limitations(),
                "oncelikliKonular", r.recommendations().stream().limit(8).map(x -> Map.of(
                        "konu", x.subjectName() + " - " + x.topicName(),
                        "puan", x.score(),
                        "gerekceler", x.reasons().stream().map(rr -> rr.text()).toList())).toList());
    }

    private List<Map<String, Object>> subjectProgress() {
        var all = topics.list(null, null);
        return subjects.list().stream().map(s -> {
            var mine = all.stream().filter(t -> t.subjectId().equals(s.id())).toList();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ders", s.name());
            m.put("toplamKonu", mine.size());
            m.put("tamamlanan", mine.stream().filter(t -> t.status() == TopicStatus.COMPLETED).count());
            m.put("devamEden", mine.stream().filter(t -> t.status() == TopicStatus.IN_PROGRESS).count());
            m.put("tekrarGerekli", mine.stream().filter(t -> t.status() == TopicStatus.NEEDS_REVISION).count());
            m.put("toplamCalismaDakika", mine.stream().mapToLong(t -> t.actualMinutes()).sum());
            return m;
        }).toList();
    }

    private static int intArg(Map<String, Object> args, String key, int def) {
        Object v = args == null ? null : args.get(key);
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s) {
            try { return Integer.parseInt(s.trim()); } catch (NumberFormatException ignored) { return def; }
        }
        return def;
    }
}
