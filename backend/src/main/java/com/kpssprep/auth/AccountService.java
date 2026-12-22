package com.kpssprep.auth;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.CurrentUserProvider;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/** Kullanıcı adı ve şifre: doğrulama ve belirleme. Şifrenin kendisi saklanmaz ve loglanmaz. */
@Service
public class AccountService {

    static final int MIN_PASSWORD = 12;
    static final int MAX_PASSWORD_BYTES = 72; // BCrypt'in sınırı

    private record Account(long id, String username, String hash) {
    }

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public AccountService(JdbcClient jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.dummyHash = encoder.encode("olmayan-kullanici");
    }

    public boolean isConfigured() {
        return jdbc.sql("select exists(select 1 from app_user where password_hash is not null)").query(Boolean.class).single();
    }

    /** Kullanıcı adı yanlışsa da bir özet hesaplanır: yanıt süresinden "bu kullanıcı var mı?" anlaşılmasın. */
    public Optional<AppUser> authenticate(String username, String password) {
        Optional<Account> account = jdbc.sql("select id, username, password_hash as hash from app_user where username = :u")
                .param("u", normalize(username)).query(Account.class).optional();
        boolean matches = encoder.matches(password, account.map(Account::hash).orElse(dummyHash));
        return matches ? account.map(a -> new AppUser(a.id(), a.username())) : Optional.empty();
    }

    /** Giriş bilgilerini belirler veya değiştirir. Açık tüm oturumlar kapanır: eski şifreyle girilmiş cihaz kalmaz. */
    @Transactional
    public void setCredentials(String username, String password) {
        String name = normalize(username);
        if (!name.matches("[a-z0-9._-]{3,50}")) {
            throw new BusinessRuleException("Kullanıcı adı 3-50 karakter olmalı; yalnızca İngilizce harf, rakam, nokta, tire ve alt çizgi kullanılabilir.");
        }
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new BusinessRuleException("Şifre en az " + MIN_PASSWORD + " karakter olmalı.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BusinessRuleException("Şifre çok uzun (en fazla " + MAX_PASSWORD_BYTES + " bayt).");
        }
        jdbc.sql("update app_user set username = :u, password_hash = :h where id = :id")
                .param("u", name).param("h", encoder.encode(password)).param("id", CurrentUserProvider.DEFAULT_USER_ID).update();
        jdbc.sql("delete from spring_session").update();
    }

    private static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
