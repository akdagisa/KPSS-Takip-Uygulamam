package com.kpssprep.auth;

import com.kpssprep.common.BusinessRuleException;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Girişin tamamı: gerçek PostgreSQL, gerçek güvenlik filtreleri ve veritabanındaki oturumlar. */
@SpringBootTest(properties = "app.backup.enabled=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AuthIntegrationTest {

    static final String PASSWORD = "çok-uzun-şifre-1";
    static final Set<String> OPEN = Set.of("/api/auth/status", "/api/auth/login",
            "/api/auth/register", "/api/auth/reset-password");

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired AccountService accounts;
    @Autowired LoginThrottle throttle;
    @Autowired JdbcClient jdbc;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    @BeforeEach
    void setUp() {
        accounts.setCredentials("isa", PASSWORD);
        throttle.reset("127.0.0.1");
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)));
    }

    private Cookie loggedIn() throws Exception {
        return login("isa", PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getCookie("KPSS_OTURUM");
    }

    /** Yeni bir controller eklendiğinde bu test onu kendiliğinden kapsar. */
    @Test
    void everyApiEndpointRejectsAnonymousRequests() throws Exception {
        int checked = 0;
        for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith("/api") || OPEN.contains(pattern)) continue;
                for (RequestMethod method : info.getMethodsCondition().getMethods()) {
                    String url = pattern.replaceAll("\\{[^}]+}", "1");
                    int code = mvc.perform(request(HttpMethod.valueOf(method.name()), url)).andReturn().getResponse().getStatus();
                    assertThat(code).as(method + " " + url).isEqualTo(401);
                    checked++;
                }
            }
        }
        assertThat(checked).isGreaterThan(40);
    }

    @Test
    void loginOpensApi_andLogoutClosesIt() throws Exception {
        Cookie cookie = loggedIn();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getAttribute("SameSite")).isEqualToIgnoringCase("strict");
        assertThat(cookie.getMaxAge()).isEqualTo(30 * 24 * 3600);

        mvc.perform(get("/api/dashboard").cookie(cookie)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/status").cookie(cookie)).andExpect(jsonPath("$.username").value("isa"));
        mvc.perform(post("/api/auth/logout").cookie(cookie)).andExpect(status().isNoContent());
        mvc.perform(get("/api/dashboard").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void usernameIgnoresCaseAndSpaces_butWrongCredentialsLookTheSame() throws Exception {
        login(" Isa ", PASSWORD).andExpect(status().isOk());
        login("isa", "yanlış-şifre-123").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Kullanıcı adı veya şifre yanlış."));
        login("baskasi", PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Kullanıcı adı veya şifre yanlış."));
    }

    @Test
    void afterFiveWrongAttempts_evenCorrectPasswordWaits() throws Exception {
        for (int i = 0; i < 5; i++) login("isa", "yanlış-şifre-123").andExpect(status().isUnauthorized());
        login("isa", PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void logoutAllClosesOtherDevices() throws Exception {
        Cookie phone = loggedIn();
        Cookie computer = loggedIn();
        mvc.perform(post("/api/auth/logout-all").cookie(computer)).andExpect(status().isNoContent());
        mvc.perform(get("/api/dashboard").cookie(phone)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard").cookie(computer)).andExpect(status().isUnauthorized());
    }

    @Test
    void changingPasswordClosesSessions_andPasswordIsStoredOnlyAsHash() throws Exception {
        Cookie cookie = loggedIn();
        accounts.setCredentials("isa", "yepyeni-bir-şifre");
        mvc.perform(get("/api/dashboard").cookie(cookie)).andExpect(status().isUnauthorized());
        login("isa", PASSWORD).andExpect(status().isUnauthorized());
        login("isa", "yepyeni-bir-şifre").andExpect(status().isOk());
        assertThat(jdbc.sql("select password_hash from app_user where id = 1").query(String.class).single()).startsWith("$2a$");
    }

    @Test
    void weakCredentialsAreRejected() {
        assertThatThrownBy(() -> accounts.setCredentials("isa", "kısa")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> accounts.setCredentials("isa", "ş".repeat(40))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> accounts.setCredentials("i a", PASSWORD)).isInstanceOf(BusinessRuleException.class);
        assertThat(accounts.authenticate("isa", PASSWORD)).isPresent(); // eski bilgiler bozulmadı
    }

    @Test
    void statusTellsWhenNoPasswordIsSet() throws Exception {
        jdbc.sql("update app_user set username = null, password_hash = null").update();
        mvc.perform(get("/api/auth/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false)).andExpect(jsonPath("$.authenticated").value(false));
        login("isa", PASSWORD).andExpect(status().isUnauthorized());
    }
}
