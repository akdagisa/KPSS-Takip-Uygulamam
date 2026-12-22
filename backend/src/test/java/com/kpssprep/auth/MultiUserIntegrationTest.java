package com.kpssprep.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Davetle hesap açma, hesap yönetimi ve en önemlisi: hiç kimse başkasının kaydını göremez, değiştiremez. */
@SpringBootTest(properties = {"app.backup.enabled=false", "app.ai.enabled=false"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class MultiUserIntegrationTest {

    static final String PASSWORD = "çok-uzun-şifre-1";
    static final String SECRET = "GIZLI"; // sahibin girdiği her metinde geçer

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired AccountService accounts;
    @Autowired LoginThrottle throttle;
    @Autowired JdbcClient jdbc;
    @Autowired ObjectMapper json;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    Cookie owner;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.sql("delete from mock_exam").update();
        jdbc.sql("delete from app_user where id <> 1").update();
        for (String t : List.of("study_session", "study_task", "subject", "calendar_event", "milestone", "account_code",
                "exam_type", "quote where not is_builtin")) {
            jdbc.sql("delete from " + t).update();
        }
        for (String k : List.of("127.0.0.1", "kod:127.0.0.1", "sifre:1")) throttle.reset(k);
        accounts.setCredentials("isa", PASSWORD);
        owner = login("isa", PASSWORD);
    }

    // ------------------------------------------------------------------ yardımcılar

    private MockHttpServletResponse call(Cookie who, String method, String url, String body) throws Exception {
        MockHttpServletRequestBuilder r = request(HttpMethod.valueOf(method), url);
        if (who != null) r.cookie(who);
        if (body != null) r.contentType(MediaType.APPLICATION_JSON).content(body);
        MockHttpServletResponse res = mvc.perform(r).andReturn().getResponse();
        res.setCharacterEncoding("UTF-8");
        return res;
    }

    private JsonNode ok(Cookie who, String method, String url, String body) throws Exception {
        MockHttpServletResponse res = call(who, method, url, body);
        assertThat(res.getStatus()).as(method + " " + url + " -> " + text(res)).isBetween(200, 299);
        return json.readTree(text(res));
    }

    private static String text(MockHttpServletResponse res) {
        return new String(res.getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private Cookie login(String username, String password) throws Exception {
        MockHttpServletResponse res = call(null, "POST", "/api/auth/login",
                "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password));
        assertThat(res.getStatus()).as(text(res)).isEqualTo(200);
        return res.getCookie("KPSS_OTURUM");
    }

    private String invite() throws Exception {
        return ok(owner, "POST", "/api/users/invites", null).get("code").asText();
    }

    private MockHttpServletResponse register(String code, String username) throws Exception {
        return call(null, "POST", "/api/auth/register",
                "{\"code\":\"%s\",\"username\":\"%s\",\"password\":\"%s\"}".formatted(code, username, PASSWORD));
    }

    private Cookie friend() throws Exception {
        MockHttpServletResponse res = register(invite(), "arkadas");
        assertThat(res.getStatus()).as(text(res)).isEqualTo(201);
        return res.getCookie("KPSS_OTURUM");
    }

    private long idOf(String username) {
        return jdbc.sql("select id from app_user where username = :u").param("u", username).query(Long.class).single();
    }

    /** Her modülde bir kayıt; dönen değer adres parçası -> id. */
    private Map<String, Long> fill(Cookie who, String label) throws Exception {
        Map<String, Long> ids = new LinkedHashMap<>();
        long subject = ok(who, "POST", "/api/subjects", "{\"name\":\"%s ders\",\"color\":\"#ef4444\"}".formatted(label)).get("id").asLong();
        long topic = ok(who, "POST", "/api/subjects/" + subject + "/topics", "{\"name\":\"%s konu\"}".formatted(label)).get("id").asLong();
        ids.put("subjects", subject);
        ids.put("topics", topic);
        ok(who, "POST", "/api/topics/" + topic + "/reviews", "{\"quality\":2,\"notes\":\"%s\"}".formatted(label));
        ids.put("tasks", ok(who, "POST", "/api/tasks", """
                {"taskDate":"2026-12-22","plannedMinutes":30,"studyType":"LEARNING","topicId":%d,"notes":"%s"}""".formatted(topic, label)).get("id").asLong());
        ids.put("sessions", ok(who, "POST", "/api/sessions", """
                {"clientRequestId":"%s","topicId":%d,"startedAt":"2026-12-10T10:00:00Z","endedAt":"2026-12-10T11:00:00Z",
                 "studyType":"PRACTICE","notes":"%s"}""".formatted(UUID.randomUUID(), topic, label)).get("id").asLong());
        long type = ok(who, "POST", "/api/exam-types", "{\"name\":\"%s tür\",\"wrongsPerCorrect\":4}".formatted(label)).get("id").asLong();
        ids.put("exam-types", type);
        ids.put("mock-exams", ok(who, "POST", "/api/mock-exams", """
                {"examTypeId":%d,"name":"%s deneme","examDate":"2026-12-12","weakTopicIds":[%d],
                 "results":[{"subjectId":%d,"correctCount":5,"wrongCount":1,"blankCount":0}]}""".formatted(type, label, topic, subject)).get("id").asLong());
        ids.put("milestones", ok(who, "POST", "/api/milestones", "{\"title\":\"%s hedef\",\"targetDate\":\"2027-01-10\"}".formatted(label)).get("id").asLong());
        ids.put("calendar/events", ok(who, "POST", "/api/calendar/events",
                "{\"title\":\"%s etkinlik\",\"category\":\"OTHER\",\"startDate\":\"2027-01-10\"}".formatted(label)).get("id").asLong());
        ids.put("quotes", ok(who, "POST", "/api/quotes",
                "{\"category\":\"SOZ\",\"text\":\"%s söz\",\"source\":\"%s\"}".formatted(label, label)).get("id").asLong());
        return ids;
    }

    private String snapshot(Cookie who) throws Exception {
        var file = (com.fasterxml.jackson.databind.node.ObjectNode) ok(who, "GET", "/api/export/backup", null);
        file.remove("exportedAt");
        return file.toString();
    }

    // ------------------------------------------------------------------ ayrım

    /** Yeni bir GET adresi eklendiğinde bu test onu kendiliğinden kapsar. */
    @Test
    void friendSeesNothingOfTheOwner_onAnyReadEndpoint() throws Exception {
        Map<String, Long> ids = fill(owner, SECRET);
        Cookie friend = friend();
        int checked = 0, seenByOwner = 0;
        for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
            if (!info.getMethodsCondition().getMethods().contains(RequestMethod.GET)) continue;
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith("/api")) continue;
                for (String url : readUrls(pattern, ids)) {
                    assertThat(text(call(friend, "GET", url, null))).as("arkadaş GET " + url).doesNotContain(SECRET);
                    if (text(call(owner, "GET", url, null)).contains(SECRET)) seenByOwner++;
                    checked++;
                }
            }
        }
        assertThat(checked).isGreaterThan(20);
        assertThat(seenByOwner).as("sahip kendi kayıtlarını görmeli, yoksa test bir şey kanıtlamaz").isGreaterThan(12);
    }

    private static List<String> readUrls(String pattern, Map<String, Long> ids) {
        String range = pattern.equals("/api/sessions") ? "?from=2026-12-01T00:00:00Z&to=2026-12-31T00:00:00Z" : "?from=2026-12-01&to=2027-01-31";
        if (pattern.equals("/api/reports/weekly")) range = "?date=2026-12-10";
        if (pattern.equals("/api/reports/monthly")) range = "?month=2026-12";
        if (pattern.contains("{dataset}")) {
            return List.of("/api/export/csv/sessions", "/api/export/csv/topics", "/api/export/csv/mock-exams");
        }
        String url = pattern;
        for (var e : ids.entrySet()) url = url.replaceFirst("^/api/" + e.getKey() + "/\\{[^}]+}", "/api/" + e.getKey() + "/" + e.getValue());
        return List.of(url.replaceAll("\\{[^}]+}", "kpss-lisans-gygk") + range);
    }

    @Test
    void friendCannotChangeDeleteOrLinkToTheOwnersRecords() throws Exception {
        Map<String, Long> ids = fill(owner, SECRET);
        Cookie friend = friend();
        String before = snapshot(owner);

        for (var e : ids.entrySet()) {
            assertThat(call(friend, "DELETE", "/api/" + e.getKey() + "/" + e.getValue(), null).getStatus()).as("DELETE " + e.getKey()).isEqualTo(404);
        }
        long subject = ids.get("subjects"), topic = ids.get("topics"), task = ids.get("tasks"), type = ids.get("exam-types");
        List<String[]> attempts = List.of(
                new String[]{"PUT", "/api/subjects/" + subject, "{\"name\":\"X\",\"color\":\"#ef4444\"}"},
                new String[]{"PUT", "/api/topics/" + topic, "{\"name\":\"X\"}"},
                new String[]{"POST", "/api/subjects/" + subject + "/topics", "{\"name\":\"X\"}"},
                new String[]{"POST", "/api/topics/" + topic + "/reviews", "{\"quality\":5}"},
                new String[]{"PATCH", "/api/tasks/" + task + "/status", "{\"status\":\"DONE\"}"},
                new String[]{"POST", "/api/tasks/" + task + "/carry-over", "{\"targetDate\":\"2026-12-25\"}"},
                new String[]{"PATCH", "/api/milestones/" + ids.get("milestones") + "/complete", "{\"completed\":true}"},
                new String[]{"PATCH", "/api/quotes/" + ids.get("quotes"), "{\"active\":false}"},
                new String[]{"PUT", "/api/exam-types/" + type, "{\"name\":\"X\",\"wrongsPerCorrect\":3}"},
                new String[]{"POST", "/api/tasks", "{\"taskDate\":\"2026-12-22\",\"plannedMinutes\":30,\"studyType\":\"LEARNING\",\"topicId\":" + topic + "}"},
                new String[]{"POST", "/api/sessions", "{\"clientRequestId\":\"" + UUID.randomUUID() + "\",\"taskId\":" + task
                        + ",\"startedAt\":\"2026-12-10T10:00:00Z\",\"endedAt\":\"2026-12-10T11:00:00Z\",\"studyType\":\"LEARNING\"}"},
                new String[]{"POST", "/api/mock-exams", "{\"examTypeId\":" + type + ",\"name\":\"X\",\"examDate\":\"2026-12-12\",\"results\":[{\"subjectId\":"
                        + subject + ",\"correctCount\":1,\"wrongCount\":0,\"blankCount\":0}],\"weakTopicIds\":[]}"});
        for (String[] a : attempts) {
            assertThat(call(friend, a[0], a[1], a[2]).getStatus()).as(a[0] + " " + a[1]).isEqualTo(404);
        }
        assertThat(snapshot(owner)).isEqualTo(before);
    }

    @Test
    void restoringABackupReplacesOnlyTheCallersRecords() throws Exception {
        fill(owner, SECRET);
        Cookie friend = friend();
        fill(friend, "ARKADAS");
        String ownerBefore = snapshot(owner);
        String friendFile = text(call(friend, "GET", "/api/export/backup", null));

        ok(friend, "POST", "/api/import/backup?confirm=REPLACE_ALL", friendFile);
        assertThat(snapshot(owner)).isEqualTo(ownerBefore);
        assertThat(ok(friend, "GET", "/api/subjects", null).toString()).contains("ARKADAS ders");

        // Sahibin dosyası sahibin oturum kimliklerini taşır: başka hesaba yüklenemez, iki taraf da değişmez.
        String ownerFile = text(call(owner, "GET", "/api/export/backup", null));
        assertThat(call(friend, "POST", "/api/import/backup?confirm=REPLACE_ALL", ownerFile).getStatus()).isEqualTo(400);
        assertThat(snapshot(owner)).isEqualTo(ownerBefore);
        assertThat(ok(friend, "GET", "/api/subjects", null).toString()).contains("ARKADAS ders");
    }

    // ------------------------------------------------------------------ davet ve hesaplar

    @Test
    void newAccountStartsEmptyButReady() throws Exception {
        ok(owner, "POST", "/api/quotes", "{\"category\":\"SOZ\",\"text\":\"sahibin kendi sözü\",\"source\":\"x\"}");
        Cookie friend = friend();
        for (String url : List.of("/api/dashboard", "/api/quotes/today", "/api/analysis/weak-topics", "/api/reports/weekly", "/api/export/backup")) {
            ok(friend, "GET", url, null);
        }
        assertThat(ok(friend, "GET", "/api/subjects", null)).isEmpty();
        assertThat(ok(friend, "GET", "/api/exam-types", null)).hasSize(1);
        assertThat(ok(friend, "GET", "/api/quotes", null)).hasSize(33);
        JsonNode status = ok(friend, "GET", "/api/auth/status", null);
        assertThat(status.get("username").asText()).isEqualTo("arkadas");
        assertThat(status.get("owner").asBoolean()).isFalse();
        assertThat(ok(owner, "GET", "/api/auth/status", null).get("owner").asBoolean()).isTrue();
    }

    @Test
    void inviteWorksOnce_evenWhenUsedTwiceAtTheSameMoment() throws Exception {
        String code = invite();
        List<Callable<Integer>> both = List.of(() -> register(code, "birinci").getStatus(), () -> register(code, "ikinci").getStatus());
        List<Integer> results = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (var f : pool.invokeAll(both)) results.add(f.get());
        }
        assertThat(results).containsExactlyInAnyOrder(201, 400);
        assertThat(accounts.users()).hasSize(2);
    }

    @Test
    void inviteSurvivesTypos_takenUsernameAndLowercase_butNotExpiry() throws Exception {
        String code = invite();
        assertThat(jdbc.sql("select code_hash from account_code").query(String.class).single()).isNotEqualTo(code).hasSize(64);
        assertThat(register(code, "isa").getStatus()).isEqualTo(409);          // ad dolu: kod harcanmaz
        assertThat(register("AAAA-BBBB-CCCC-DDDD", "biri").getStatus()).isEqualTo(400);
        assertThat(register(code.toLowerCase().replace("-", " "), "biri").getStatus()).isEqualTo(201);

        String old = invite();
        jdbc.sql("update account_code set expires_at = now() - interval '1 minute'").update();
        assertThat(register(old, "geciken").getStatus()).isEqualTo(400);
    }

    @Test
    void guessingCodesIsSlowedDown_withoutBlockingLogin() throws Exception {
        String code = invite();
        for (int i = 0; i < 5; i++) assertThat(register("AAAA-BBBB-CCCC-DDD" + (i + 2), "biri").getStatus()).isEqualTo(400);
        assertThat(register(code, "biri").getStatus()).isEqualTo(429);
        login("isa", PASSWORD);
    }

    @Test
    void onlyTheOwnerManagesAccounts() throws Exception {
        Cookie friend = friend();
        long friendId = idOf("arkadas");
        assertThat(call(friend, "GET", "/api/users", null).getStatus()).isEqualTo(403);
        assertThat(call(friend, "POST", "/api/users/invites", null).getStatus()).isEqualTo(403);
        assertThat(call(friend, "POST", "/api/users/" + friendId + "/reset-code", null).getStatus()).isEqualTo(403);
        assertThat(call(friend, "DELETE", "/api/users/" + friendId, null).getStatus()).isEqualTo(403);
        assertThat(call(friend, "POST", "/api/backup/auto/run", null).getStatus()).isEqualTo(403);
        assertThat(call(owner, "DELETE", "/api/users/1", null).getStatus()).isEqualTo(400);
        assertThat(call(owner, "POST", "/api/users/1/reset-code", null).getStatus()).isEqualTo(400);
        assertThat(call(owner, "DELETE", "/api/users/999999", null).getStatus()).isEqualTo(404);
        assertThat(ok(owner, "GET", "/api/users", null)).hasSize(2);
    }

    @Test
    void deletingAnAccountRemovesItsRecordsAndSessions_ownerUntouched() throws Exception {
        fill(owner, SECRET);
        Cookie friend = friend();
        fill(friend, "ARKADAS");
        String before = snapshot(owner);
        ok(owner, "DELETE", "/api/users/" + idOf("arkadas"), null);
        assertThat(call(friend, "GET", "/api/subjects", null).getStatus()).isEqualTo(401);
        assertThat(jdbc.sql("select count(*) from subject where user_id <> 1").query(Long.class).single()).isZero();
        assertThat(snapshot(owner)).isEqualTo(before);
    }

    @Test
    void resetCodeSetsANewPasswordOnce_andClosesOldSessions() throws Exception {
        Cookie friend = friend();
        String url = "/api/users/" + idOf("arkadas") + "/reset-code";
        String first = ok(owner, "POST", url, null).get("code").asText();
        String second = ok(owner, "POST", url, null).get("code").asText();
        String body = "{\"code\":\"%s\",\"password\":\"yepyeni-bir-şifre\"}";
        assertThat(call(null, "POST", "/api/auth/reset-password", body.formatted(first)).getStatus()).isEqualTo(400); // yenisi öncekini geçersiz kılar
        assertThat(register(second, "biri").getStatus()).isEqualTo(400);                                             // yenileme kodu davet yerine geçmez
        assertThat(call(null, "POST", "/api/auth/reset-password", body.formatted(second)).getStatus()).isEqualTo(200);
        assertThat(call(null, "POST", "/api/auth/reset-password", body.formatted(second)).getStatus()).isEqualTo(400);
        assertThat(call(friend, "GET", "/api/subjects", null).getStatus()).isEqualTo(401);
        login("arkadas", "yepyeni-bir-şifre");
        ok(owner, "GET", "/api/subjects", null);
    }

    @Test
    void changingOwnPasswordKeepsThisDevice_closesOthers_andLeavesOtherUsersAlone() throws Exception {
        Cookie friend = friend();
        Cookie phone = login("isa", PASSWORD);
        String body = "{\"currentPassword\":\"%s\",\"newPassword\":\"yepyeni-bir-şifre\"}";
        assertThat(call(owner, "POST", "/api/auth/change-password", body.formatted("yanlış-şifre-123")).getStatus()).isEqualTo(400);
        ok(owner, "POST", "/api/auth/change-password", body.formatted(PASSWORD));
        ok(owner, "GET", "/api/subjects", null);
        assertThat(call(phone, "GET", "/api/subjects", null).getStatus()).isEqualTo(401);
        ok(friend, "GET", "/api/subjects", null);

        accounts.setCredentials("isa", PASSWORD); // KPSS-Sifre.bat
        assertThat(call(owner, "GET", "/api/subjects", null).getStatus()).isEqualTo(401);
        ok(friend, "GET", "/api/subjects", null);
    }
}
