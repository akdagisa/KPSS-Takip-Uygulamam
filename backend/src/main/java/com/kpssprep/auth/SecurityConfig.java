package com.kpssprep.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * Kapı görevlisi: her istek controller'a varmadan önce buradan geçer.
 *
 * <p>Kural tersine kurulu: /api altındaki HER adres kapalı, yalnızca giriş, davetle kayıt ve şifre yenileme açık
 * (son ikisi geçerli bir kod ister).
 * Böylece ileride eklenen bir adres unutulsa bile kendiliğinden korunur. /api dışındakiler (HTML, JS, simgeler)
 * açıktır; giriş ekranının kendisi de bu dosyalardan gelir ve içlerinde kişisel veri yoktur.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http, SecurityContextRepository contexts, ObjectMapper json) throws Exception {
        return http
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/auth/status", "/api/auth/login",
                                "/api/auth/register", "/api/auth/reset-password").permitAll()
                        .requestMatchers("/api", "/api/**").authenticated()
                        .anyRequest().permitAll())
                .securityContext(c -> c.securityContextRepository(contexts))
                // CSRF: oturum çerezi SameSite=Strict (application.yml). Başka bir siteden gelen istekte tarayıcı
                // çerezi hiç göndermez, istek 401 alır; bu yüzden ayrıca CSRF anahtarı taşınmıyor.
                .csrf(AbstractHttpConfigurer::disable)
                // Giriş ve çıkış AuthController'da; Spring'in hazır HTML sayfaları kullanılmıyor.
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .exceptionHandling(e -> e.authenticationEntryPoint((request, response, ex) -> {
                    ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Devam etmek için giriş yap.");
                    body.setTitle("Giriş gerekli");
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                    response.setCharacterEncoding("UTF-8");
                    json.writeValue(response.getWriter(), body);
                }))
                .build();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
