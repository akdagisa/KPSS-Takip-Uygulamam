package com.kpssprep.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** configured=false: henüz şifre belirlenmemiş; giriş ekranı ne yapılacağını anlatır. */
    public record Status(boolean authenticated, boolean configured, String username) {
    }

    public record LoginRequest(@NotBlank(message = "Kullanıcı adı boş olamaz") @Size(max = 100) String username,
                               @NotBlank(message = "Şifre boş olamaz") @Size(max = 200) String password) {
        @Override
        public String toString() {
            return "LoginRequest[username=" + username + "]"; // şifre yanlışlıkla loglanmasın
        }
    }

    private final AccountService accounts;
    private final LoginThrottle throttle;
    private final SecurityContextRepository contexts;
    private final FindByIndexNameSessionRepository<?> sessions;

    public AuthController(AccountService accounts, LoginThrottle throttle, SecurityContextRepository contexts,
                          FindByIndexNameSessionRepository<?> sessions) {
        this.accounts = accounts;
        this.throttle = throttle;
        this.contexts = contexts;
        this.sessions = sessions;
    }

    @GetMapping("/status")
    public Status status(@AuthenticationPrincipal AppUser user) {
        return user != null ? new Status(true, true, user.username()) : new Status(false, accounts.isConfigured(), null);
    }

    @PostMapping("/login")
    public Status login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        String address = request.getRemoteAddr();
        if (!throttle.tryAcquire(address)) {
            throw error(HttpStatus.TOO_MANY_REQUESTS, "Çok fazla deneme",
                    "Çok fazla yanlış deneme yapıldı. " + LoginThrottle.WAIT.toMinutes() + " dakika sonra tekrar dene.");
        }
        AppUser user = accounts.authenticate(body.username(), body.password())
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Giriş başarısız", "Kullanıcı adı veya şifre yanlış."));
        throttle.reset(address);

        // Eski oturum varsa kapatılır, yeni ve rastgele bir oturum anahtarı verilir (session fixation önlemi).
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return new Status(true, true, user.username());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
    }

    /** Bu cihaz dahil tüm cihazlardan çıkış: kullanıcının bütün oturumları veritabanından silinir. */
    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(@AuthenticationPrincipal AppUser user, HttpServletRequest request) {
        sessions.findByPrincipalName(user.username()).keySet().forEach(sessions::deleteById);
        logout(request);
    }

    private static ErrorResponseException error(HttpStatus status, String title, String detail) {
        ErrorResponseException ex = new ErrorResponseException(status);
        ex.setTitle(title);
        ex.setDetail(detail);
        return ex;
    }
}
