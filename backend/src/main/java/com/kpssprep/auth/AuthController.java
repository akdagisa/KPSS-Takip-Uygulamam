package com.kpssprep.auth;

import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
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
    public record Status(boolean authenticated, boolean configured, String username, boolean owner) {
        static Status of(AppUser user) {
            return new Status(true, true, user.username(), user.id() == CurrentUserProvider.DEFAULT_USER_ID);
        }
    }

    public record LoginRequest(@NotBlank(message = "Kullanıcı adı boş olamaz") @Size(max = 100) String username,
                               @NotBlank(message = "Şifre boş olamaz") @Size(max = 200) String password) {
        @Override
        public String toString() {
            return "LoginRequest[username=" + username + "]"; // şifre yanlışlıkla loglanmasın
        }
    }

    public record RegisterRequest(@NotBlank(message = "Davet kodu boş olamaz") @Size(max = 50) String code,
                                  @NotBlank(message = "Kullanıcı adı boş olamaz") @Size(max = 100) String username,
                                  @NotBlank(message = "Şifre boş olamaz") @Size(max = 200) String password) {
        @Override
        public String toString() {
            return "RegisterRequest[username=" + username + "]";
        }
    }

    public record ResetRequest(@NotBlank(message = "Yenileme kodu boş olamaz") @Size(max = 50) String code,
                               @NotBlank(message = "Şifre boş olamaz") @Size(max = 200) String password) {
        @Override
        public String toString() {
            return "ResetRequest[]";
        }
    }

    public record ChangePasswordRequest(@NotBlank(message = "Şu anki şifre boş olamaz") @Size(max = 200) String currentPassword,
                                        @NotBlank(message = "Yeni şifre boş olamaz") @Size(max = 200) String newPassword) {
        @Override
        public String toString() {
            return "ChangePasswordRequest[]";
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
        return user != null ? Status.of(user) : new Status(false, accounts.isConfigured(), null, false);
    }

    @PostMapping("/login")
    public Status login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        String address = request.getRemoteAddr();
        requireAttempt(address, "yanlış deneme");
        AppUser user = accounts.authenticate(body.username(), body.password())
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Giriş başarısız", "Kullanıcı adı veya şifre yanlış."));
        throttle.reset(address);
        return signIn(user, request, response);
    }

    /** Davet koduyla yeni hesap. Kod denemeleri giriş denemelerinden ayrı sayılır. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Status register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request, HttpServletResponse response) {
        String key = "kod:" + request.getRemoteAddr();
        requireAttempt(key, "deneme");
        AppUser user;
        try {
            user = accounts.register(body.code(), body.username(), body.password());
        } catch (ConflictException e) {
            throttle.reset(key); // kod doğruydu, yalnızca kullanıcı adı dolu
            throw e;
        }
        throttle.reset(key);
        return signIn(user, request, response);
    }

    @PostMapping("/reset-password")
    public Status resetPassword(@Valid @RequestBody ResetRequest body, HttpServletRequest request, HttpServletResponse response) {
        String key = "kod:" + request.getRemoteAddr();
        requireAttempt(key, "deneme");
        AppUser user = accounts.resetPassword(body.code(), body.password());
        throttle.reset(key);
        return signIn(user, request, response);
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AppUser user, @Valid @RequestBody ChangePasswordRequest body,
                               HttpServletRequest request) {
        String key = "sifre:" + user.id();
        requireAttempt(key, "deneme");
        accounts.changePassword(user, body.currentPassword(), body.newPassword(), request.getSession().getId());
        throttle.reset(key);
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

    private void requireAttempt(String key, String what) {
        if (!throttle.tryAcquire(key)) {
            throw error(HttpStatus.TOO_MANY_REQUESTS, "Çok fazla deneme",
                    "Çok fazla " + what + " yapıldı. " + LoginThrottle.WAIT.toMinutes() + " dakika sonra tekrar dene.");
        }
    }

    private Status signIn(AppUser user, HttpServletRequest request, HttpServletResponse response) {
        // Eski oturum varsa kapatılır, yeni ve rastgele bir oturum anahtarı verilir (session fixation önlemi).
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return Status.of(user);
    }

    private static ErrorResponseException error(HttpStatus status, String title, String detail) {
        ErrorResponseException ex = new ErrorResponseException(status);
        ex.setTitle(title);
        ex.setDetail(detail);
        return ex;
    }
}
