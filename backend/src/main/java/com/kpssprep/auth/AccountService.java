package com.kpssprep.auth;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Hesaplar: giriş, davetle kayıt, şifre işlemleri ve hesap silme. Şifrenin kendisi saklanmaz ve loglanmaz. */
@Service
public class AccountService {

    static final int MIN_PASSWORD = 12;
    static final int MAX_PASSWORD_BYTES = 72; // BCrypt'in sınırı

    private static final String USERNAME_TAKEN = "Bu kullanıcı adı alınmış, başka bir ad seç.";

    public record UserSummary(long id, String username, Instant createdAt, boolean owner) {
    }

    private record Account(long id, String username, String hash) {
    }

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final AccountCodes codes;
    private final String dummyHash;

    public AccountService(JdbcClient jdbc, PasswordEncoder encoder, AccountCodes codes) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.codes = codes;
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

    /** Sahibin giriş bilgilerini belirler veya değiştirir (KPSS-Sifre.bat). Sahibin açık oturumları kapanır, diğer hesaplar etkilenmez. */
    @Transactional
    public void setCredentials(String username, String password) {
        long id = CurrentUserProvider.DEFAULT_USER_ID;
        String name = requireValidUsername(username);
        String hash = hash(password);
        closeSessions(id, null); // oturumlar eski kullanıcı adıyla kayıtlı: ad değişmeden önce kapatılır
        try {
            jdbc.sql("update app_user set username = :u, password_hash = :h where id = :id")
                    .param("u", name).param("h", hash).param("id", id).update();
        } catch (DuplicateKeyException e) {
            throw new ConflictException(USERNAME_TAKEN);
        }
    }

    // ------------------------------------------------------------------ davet, yenileme kodu, hesaplar

    @Transactional
    public AccountCodes.Issued invite() {
        return codes.issue(AccountCodes.Kind.INVITE, null);
    }

    /** Davet koduyla yeni hesap açar. Ayarlar, varsayılan net kuralı ve hazır sözler hesapla birlikte gelir. */
    @Transactional
    public AppUser register(String code, String username, String password) {
        String name = requireValidUsername(username);
        String hash = hash(password);
        codes.redeem(AccountCodes.Kind.INVITE, code);
        long id;
        try {
            id = jdbc.sql("insert into app_user (display_name, username, password_hash) values (:u, :u, :h) returning id")
                    .param("u", name).param("h", hash).query(Long.class).single();
        } catch (DuplicateKeyException e) {
            throw new ConflictException(USERNAME_TAKEN);
        }
        jdbc.sql("insert into user_settings (user_id, target_exam_year, weekly_goal_minutes) values (:id, 2028, 360)")
                .param("id", id).update();
        jdbc.sql("""
                insert into exam_type (user_id, name, wrongs_per_correct, description)
                values (:id, 'Varsayılan (4 yanlış = 1 doğru)', 4,
                        'Düzenlenebilir varsayılan kural. Resmî kuralı ÖSYM kılavuzundan doğrulayıp güncelleyin.')
                """).param("id", id).update();
        // Yalnızca hazır sözler kopyalanır; sahibin kendi eklediği sözler kişiseldir.
        jdbc.sql("""
                insert into quote (user_id, sort_order, category, text, source, is_builtin)
                select :id, sort_order, category, text, source, true from quote where user_id = :owner and is_builtin
                """).param("id", id).param("owner", CurrentUserProvider.DEFAULT_USER_ID).update();
        return new AppUser(id, name);
    }

    /** Şifresini unutan kullanıcı için. Sahip kendi şifresini KPSS-Sifre.bat ile yeniler. */
    @Transactional
    public AccountCodes.Issued resetCode(long userId) {
        requireOtherUser(userId);
        return codes.issue(AccountCodes.Kind.RESET, userId);
    }

    @Transactional
    public AppUser resetPassword(String code, String password) {
        String hash = hash(password);
        long id = codes.redeem(AccountCodes.Kind.RESET, code);
        savePassword(id, hash);
        closeSessions(id, null);
        return new AppUser(id, jdbc.sql("select username from app_user where id = :id").param("id", id).query(String.class).single());
    }

    /** Kullanıcının kendi şifresini değiştirmesi. İşlemi yapan cihaz açık kalır, diğerleri kapanır. */
    @Transactional
    public void changePassword(AppUser user, String current, String password, String currentSessionId) {
        if (authenticate(user.username(), current).isEmpty()) {
            throw new BusinessRuleException("Şu anki şifren yanlış.");
        }
        savePassword(user.id(), hash(password));
        closeSessions(user.id(), currentSessionId);
    }

    public List<UserSummary> users() {
        return jdbc.sql("select id, username, created_at from app_user where username is not null order by id")
                .query((rs, i) -> new UserSummary(rs.getLong("id"), rs.getString("username"),
                        rs.getTimestamp("created_at").toInstant(), rs.getLong("id") == CurrentUserProvider.DEFAULT_USER_ID)).list();
    }

    /** Hesabı ve o hesaba ait bütün kayıtları kalıcı olarak siler. */
    @Transactional
    public void delete(long userId) {
        requireOtherUser(userId);
        closeSessions(userId, null);
        // Denemeler önce: ders ve sınav türü, denemede kullanılırken silinemez (RESTRICT). Kalanı CASCADE siler.
        jdbc.sql("delete from mock_exam where user_id = :id").param("id", userId).update();
        jdbc.sql("delete from app_user where id = :id").param("id", userId).update();
    }

    private void requireOtherUser(long userId) {
        if (userId == CurrentUserProvider.DEFAULT_USER_ID) {
            throw new BusinessRuleException("Bu işlem uygulama sahibinin hesabında yapılamaz.");
        }
        if (!jdbc.sql("select exists(select 1 from app_user where id = :id)").param("id", userId).query(Boolean.class).single()) {
            throw NotFoundException.of("Kullanıcı", userId);
        }
    }

    private void savePassword(long userId, String hash) {
        jdbc.sql("update app_user set password_hash = :h where id = :id").param("h", hash).param("id", userId).update();
    }

    /** keepSessionId null ise hepsi kapanır. */
    private void closeSessions(long userId, String keepSessionId) {
        jdbc.sql("""
                delete from spring_session where principal_name = (select username from app_user where id = :id)
                  and session_id <> :keep
                """).param("id", userId).param("keep", keepSessionId == null ? "" : keepSessionId).update();
    }

    private static String requireValidUsername(String username) {
        String name = normalize(username);
        if (!name.matches("[a-z0-9._-]{3,50}")) {
            throw new BusinessRuleException("Kullanıcı adı 3-50 karakter olmalı; yalnızca İngilizce harf, rakam, nokta, tire ve alt çizgi kullanılabilir.");
        }
        return name;
    }

    private String hash(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new BusinessRuleException("Şifre en az " + MIN_PASSWORD + " karakter olmalı.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BusinessRuleException("Şifre çok uzun (en fazla " + MAX_PASSWORD_BYTES + " bayt).");
        }
        return encoder.encode(password);
    }

    private static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
