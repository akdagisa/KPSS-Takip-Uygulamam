package com.kpssprep;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Gerçek PostgreSQL (Testcontainers) + gerçek Flyway migration + tam Spring context.
 * Docker yoksa bu sınıf atlanır (disabledWithoutDocker), unit testler yine çalışır.
 * Zaman sabit: 2026-12-18 12:00 UTC (Cuma, İstanbul 15:00).
 */
@SpringBootTest(properties = "app.backup.enabled=false")
@AutoConfigureMockMvc
@WithMockUser // giriş yapılmış sayılır; girişin kendisi AuthIntegrationTest'te
@Testcontainers(disabledWithoutDocker = true)
class ApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static final Instant NOW = Instant.parse("2026-12-18T12:00:00Z");

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions putJson(String url, String body) throws Exception {
        return mvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long idOf(ResultActions result) throws Exception {
        JsonNode node = json.readTree(result.andReturn().getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    @Test
    void sessionFlow_idempotentAndOverlapSafe_andDashboardCountsOnce() throws Exception {
        long subjectId = idOf(postJson("/api/subjects", """
                {"name":"Matematik","color":"#ef4444"}""").andExpect(status().isCreated()));
        long topicId = idOf(postJson("/api/subjects/" + subjectId + "/topics", """
                {"name":"Problemler","priority":"HIGH"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NOT_STARTED")));

        UUID requestId = UUID.randomUUID();
        String session = """
                {"clientRequestId":"%s","topicId":%d,
                 "startedAt":"2026-12-18T08:00:00Z","endedAt":"2026-12-18T09:30:00Z",
                 "breakMinutes":10,"studyType":"PRACTICE",
                 "correctCount":20,"wrongCount":5,"blankCount":0}""".formatted(requestId, topicId);

        long sessionId = idOf(postJson("/api/sessions", session)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durationMinutes").value(80))   // 90 - 10 mola (DB generated column)
                .andExpect(jsonPath("$.subjectId").value(subjectId))  // konudan çözümlendi
                .andExpect(jsonPath("$.questionsSolved").value(25)));

        // Aynı istek tekrar: yeni kayıt yok, aynı kayıt 200 ile döner.
        postJson("/api/sessions", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sessionId));

        // Çakışan zaman aralığı: 409.
        postJson("/api/sessions", """
                {"clientRequestId":"%s","startedAt":"2026-12-18T09:00:00Z","endedAt":"2026-12-18T10:00:00Z",
                 "studyType":"REVIEW"}""".formatted(UUID.randomUUID()))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/topics/" + topicId))
                .andExpect(jsonPath("$.actualMinutes").value(80))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS")); // ilk çalışmada otomatik

        mvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetExamYear").value(2028))
                .andExpect(jsonPath("$.thisWeekMinutes").value(80))
                .andExpect(jsonPath("$.totalMinutes").value(80))
                .andExpect(jsonPath("$.questionsThisWeek").value(25))
                .andExpect(jsonPath("$.goalPercent").value(22))       // 80 / 360
                .andExpect(jsonPath("$.thisWeekDaily.length()").value(7))
                .andExpect(jsonPath("$.weeklyTrend.length()").value(8));
    }

    @Test
    void dailyQuote_seededByMigration_userQuotesValidated_builtinsProtected() throws Exception {
        mvc.perform(get("/api/quotes/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quote.text").isNotEmpty())
                .andExpect(jsonPath("$.quote.source").isNotEmpty());

        String text = "Test sözü " + UUID.randomUUID();
        String body = """
                {"category":"SOZ","text":"%s","source":"Test"}""".formatted(text);
        postJson("/api/quotes", body).andExpect(status().isCreated()).andExpect(jsonPath("$.builtin").value(false));
        postJson("/api/quotes", body).andExpect(status().isConflict());
        postJson("/api/quotes", """
                {"category":"SOZ","text":"  ","source":""}""").andExpect(status().isBadRequest());

        mvc.perform(delete("/api/quotes/1")).andExpect(status().isBadRequest());   // hazır söz silinmez
    }

    @Test
    void timer_onlyOneRunning_andTooShortIsRejected() throws Exception {
        long id = idOf(postJson("/api/sessions/timer/start", """
                {"clientRequestId":"%s","studyType":"LEARNING"}""".formatted(UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RUNNING")));

        postJson("/api/sessions/timer/start", """
                {"clientRequestId":"%s","studyType":"LEARNING"}""".formatted(UUID.randomUUID()))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/sessions/timer/active")).andExpect(jsonPath("$.id").value(id));

        // Saat sabit olduğundan süre 0 -> 1 dakikadan kısa.
        postJson("/api/sessions/" + id + "/stop", "{}").andExpect(status().isBadRequest());

        mvc.perform(delete("/api/sessions/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/sessions/timer/active")).andExpect(status().isNoContent());
    }

    @Test
    void mockExam_netUsesSnapshotOfRule() throws Exception {
        long typeId = idOf(postJson("/api/exam-types", """
                {"name":"Test Kuralı","wrongsPerCorrect":4}""").andExpect(status().isCreated()));
        long subjectId = idOf(postJson("/api/subjects", """
                {"name":"Türkçe"}""").andExpect(status().isCreated()));

        long examId = idOf(postJson("/api/mock-exams", """
                {"name":"Deneme 1","examDate":"2026-12-15","examTypeId":%d,
                 "results":[{"subjectId":%d,"correctCount":30,"wrongCount":8,"blankCount":2}]}"""
                .formatted(typeId, subjectId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalNet").value(28.0))
                .andExpect(jsonPath("$.results[0].net").value(28.0)));

        // Kural değişir: eski denemenin neti DEĞİŞMEMELİ.
        putJson("/api/exam-types/" + typeId, """
                {"name":"Test Kuralı","wrongsPerCorrect":2}""").andExpect(status().isOk());
        mvc.perform(get("/api/mock-exams/" + examId)).andExpect(jsonPath("$.totalNet").value(28.0));

        // Sonucu güncelle (aynı ders, yerinde güncelleme — unique kısıtı patlamamalı).
        putJson("/api/mock-exams/" + examId, """
                {"name":"Deneme 1","examDate":"2026-12-15","examTypeId":%d,
                 "results":[{"subjectId":%d,"correctCount":32,"wrongCount":4,"blankCount":4}]}"""
                .formatted(typeId, subjectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalNet").value(31.0));

        // Denemede kullanılan ders silinemez.
        mvc.perform(delete("/api/subjects/" + subjectId)).andExpect(status().isConflict());
        // Kullanılan sınav türü silinemez.
        mvc.perform(delete("/api/exam-types/" + typeId)).andExpect(status().isConflict());
    }

    @Test
    void validationErrorsAreReadable() throws Exception {
        postJson("/api/subjects", """
                {"name":"","color":"kırmızı"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.color").exists());

        postJson("/api/subjects", """
                {"name":"Tarih"}""").andExpect(status().isCreated());
        postJson("/api/subjects", """
                {"name":"tarih"}""").andExpect(status().isConflict()); // büyük/küçük harf duyarsız
    }

    @Test
    void tasks_carryOverKeepsHistory() throws Exception {
        long taskId = idOf(postJson("/api/tasks", """
                {"taskDate":"2026-12-18","startTime":"20:00","endTime":"21:30","studyType":"REVIEW"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plannedMinutes").value(90)));

        postJson("/api/tasks/" + taskId + "/carry-over", """
                {"targetDate":"2026-12-19"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.carriedFromTaskId").value(taskId))
                .andExpect(jsonPath("$.status").value("PLANNED"));

        mvc.perform(get("/api/tasks").param("from", "2026-12-18").param("to", "2026-12-19"))
                .andExpect(jsonPath("$[?(@.id == %d)].status".formatted(taskId)).value("CARRIED_OVER"));
    }
}
