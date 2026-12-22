package com.kpssprep.common;

import com.kpssprep.auth.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** İnternetteki sunucu ayarları (application-server.yml): gerçek Tomcat, önünde bir proxy varmış gibi. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("server")
@Testcontainers(disabledWithoutDocker = true)
class ServerProfileIntegrationTest {

    static final String PASSWORD = "uzun-bir-sifre-1";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired TestRestTemplate http;
    @Autowired AccountService accounts;

    private ResponseEntity<String> login(String password, String forwardedFor) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Forwarded-For", forwardedFor);
        headers.set("X-Forwarded-Proto", "https");
        return http.postForEntity("/api/auth/login",
                new HttpEntity<>(Map.of("username", "isa", "password", password), headers), String.class);
    }

    @Test
    void sessionCookieIsOnlySentOverHttps() {
        accounts.setCredentials("isa", PASSWORD);
        ResponseEntity<String> response = login(PASSWORD, "203.0.113.1");
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
                .contains("KPSS_OTURUM=", "Secure", "HttpOnly", "SameSite=Strict");
        assertThat(response.getHeaders().getFirst("Strict-Transport-Security")).isNotNull();
    }

    @Test
    void inventedAddressesDoNotBypassLoginLimit() {
        accounts.setCredentials("isa", PASSWORD);
        // Baştaki adresi istemci uydurabilir, sondakini proxy ekler: sayaç sondakine bakmalı.
        for (int i = 1; i <= 5; i++) {
            assertThat(login("yanlis-sifre-" + i, "198.51.100." + i + ", 203.0.113.2").getStatusCode().value()).isEqualTo(401);
        }
        assertThat(login(PASSWORD, "198.51.100.99, 203.0.113.2").getStatusCode().value()).isEqualTo(429);
        // Başka bir adresten gelen kişi bundan etkilenmez.
        assertThat(login(PASSWORD, "203.0.113.3").getStatusCode().value()).isEqualTo(200);
    }
}
