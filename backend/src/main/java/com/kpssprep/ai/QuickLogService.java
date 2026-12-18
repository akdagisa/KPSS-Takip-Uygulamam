package com.kpssprep.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kpssprep.ai.OllamaDtos.Message;
import com.kpssprep.ai.QuickLogDtos.CatalogSubject;
import com.kpssprep.ai.QuickLogDtos.CatalogTopic;
import com.kpssprep.ai.QuickLogDtos.LlmExtraction;
import com.kpssprep.ai.QuickLogDtos.SessionDraft;
import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.settings.SettingsService;
import com.kpssprep.subject.SubjectService;
import com.kpssprep.subject.TopicService;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** "Bugün 45 dk paragraf çalıştım, 30 soruda 24 doğru" -> oturum TASLAĞI. Veritabanına hiçbir şey yazmaz. */
@Service
public class QuickLogService {

    private final OllamaClient ollama;
    private final ObjectMapper json;
    private final SubjectService subjects;
    private final TopicService topics;
    private final SettingsService settings;
    private final Clock clock;

    public QuickLogService(OllamaClient ollama, ObjectMapper json, SubjectService subjects, TopicService topics,
                           SettingsService settings, Clock clock) {
        this.ollama = ollama;
        this.json = json;
        this.subjects = subjects;
        this.topics = topics;
        this.settings = settings;
        this.clock = clock;
    }

    public SessionDraft parse(String text) {
        LocalDateTime now = LocalDateTime.now(clock.withZone(settings.zone()));
        List<CatalogSubject> subjectCatalog = subjects.list().stream()
                .map(s -> new CatalogSubject(s.id(), s.name())).toList();
        List<CatalogTopic> topicCatalog = topics.list(null, null).stream()
                .map(t -> new CatalogTopic(t.id(), t.name(), t.subjectId(), t.subjectName())).toList();

        Message reply = ollama.chat(List.of(
                Message.system(systemPrompt(now, topicCatalog, subjectCatalog)),
                Message.user(text.trim())), null, SCHEMA, 0.0);

        LlmExtraction extraction;
        try {
            extraction = json.readValue(reply.content(), LlmExtraction.class);
        } catch (JsonProcessingException e) {
            throw new BusinessRuleException("Model anlaşılır bir yanıt üretemedi; cümleyi biraz daha açık yazıp tekrar dene.");
        }
        return SessionDraftBuilder.build(extraction, subjectCatalog, topicCatalog, now);
    }

    static String systemPrompt(LocalDateTime now, List<CatalogTopic> topics, List<CatalogSubject> subjects) {
        Map<String, List<String>> bySubject = new LinkedHashMap<>();
        subjects.forEach(s -> bySubject.put(s.subjectName(), new java.util.ArrayList<>()));
        topics.forEach(t -> bySubject.computeIfAbsent(t.subjectName(), k -> new java.util.ArrayList<>()).add(t.topicName()));
        String catalog = bySubject.isEmpty() ? "(henüz ders eklenmemiş)" : bySubject.entrySet().stream()
                .map(e -> "- " + e.getKey() + ": " + String.join(", ", e.getValue()))
                .collect(Collectors.joining("\n"));
        String day = now.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.forLanguageTag("tr-TR"));
        return """
                Görevin: kullanıcının Türkçe yazdığı çalışma kaydı cümlesinden alanları çıkarıp JSON döndürmek.
                Bugün: %s (%s), saat %s.

                Kurallar:
                - Cümlede OLMAYAN bilgiyi uydurma; o alanı null bırak.
                - "dün" = bugünden bir gün önce. Tarih biçimi YYYY-MM-DD, saat biçimi HH:mm.
                - "1,5 saat" = 90 dakika. "yarım saat" = 30 dakika.
                - subject ve topic için aşağıdaki listeden en uygun adı aynen yaz; listede yoksa kullanıcının yazdığını yaz.
                - studyType: LEARNING (konu çalıştım/öğrendim), PRACTICE (soru çözdüm), REVIEW (tekrar ettim),
                  MOCK_EXAM (deneme çözdüm), MISTAKE_ANALYSIS (yanlışlarımı inceledim).
                - correct/wrong/blank: doğru/yanlış/boş sayıları. questionsSolved: toplam çözülen soru.
                - selfRating: kullanıcı verimini 1-5 arası belirttiyse.

                Dersler ve konular:
                %s
                """.formatted(now.toLocalDate(), day, now.toLocalTime().withSecond(0).withNano(0), catalog);
    }

    /** Ollama "format" alanına verilen JSON şeması: model çıktısı bu yapıya uymak zorunda. */
    static final Map<String, Object> SCHEMA = schema();

    private static Map<String, Object> schema() {
        Map<String, Object> str = Map.of("type", List.of("string", "null"));
        Map<String, Object> num = Map.of("type", List.of("integer", "null"));
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("subject", str);
        props.put("topic", str);
        props.put("date", str);
        props.put("startTime", str);
        props.put("endTime", str);
        props.put("durationMinutes", num);
        props.put("breakMinutes", num);
        props.put("studyType", Map.of("type", List.of("string", "null"),
                "enum", java.util.Arrays.asList("LEARNING", "PRACTICE", "REVIEW", "MOCK_EXAM", "MISTAKE_ANALYSIS", null)));
        props.put("questionsSolved", num);
        props.put("correct", num);
        props.put("wrong", num);
        props.put("blank", num);
        props.put("selfRating", num);
        props.put("notes", str);
        return Map.of("type", "object", "properties", props, "required", List.copyOf(props.keySet()));
    }
}
