package com.kpssprep.auth;

import com.kpssprep.common.BusinessRuleException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Tek kullanımlık davet ve şifre yenileme kodları.
 * Kod 80 bit rastgeledir (tahmin edilemez); veritabanında yalnızca özeti durur, bu yüzden bir kez gösterilebilir.
 */
@Component
class AccountCodes {

    static final Duration VALID_FOR = Duration.ofHours(48);
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"; // karışan 0/O ve 1/I yok
    private static final int LENGTH = 16;

    enum Kind { INVITE, RESET }

    record Issued(String code, Instant expiresAt) {
    }

    private record Used(Long userId) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    AccountCodes(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** userId yalnızca RESET için doludur. */
    Issued issue(Kind kind, Long userId) {
        Instant now = clock.instant();
        jdbc.sql("delete from account_code where expires_at <= :now or user_id = :u") // eski yenileme kodu geçersiz olur
                .param("now", Timestamp.from(now)).param("u", userId, java.sql.Types.BIGINT).update();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            if (i > 0 && i % 4 == 0) code.append('-');
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        Instant expiresAt = now.plus(VALID_FOR);
        jdbc.sql("insert into account_code (kind, code_hash, user_id, expires_at) values (:k, :h, :u, :e)")
                .param("k", kind.name()).param("h", hash(code.toString())).param("u", userId, java.sql.Types.BIGINT)
                .param("e", Timestamp.from(expiresAt)).update();
        return new Issued(code.toString(), expiresAt);
    }

    /**
     * Kodu kullanır ve siler. Silme ile kontrol TEK komuttur: aynı kodla aynı anda gelen iki istekten yalnızca biri başarılı olur.
     * Çağıranın transaction'ı geri alınırsa (ör. kullanıcı adı dolu) kod da geri gelir ve tekrar denenebilir.
     *
     * @return RESET için hesabın id'si, INVITE için null
     */
    Long redeem(Kind kind, String code) {
        return jdbc.sql("delete from account_code where kind = :k and code_hash = :h and expires_at > :now returning user_id")
                .param("k", kind.name()).param("h", hash(code)).param("now", Timestamp.from(clock.instant()))
                .query((rs, i) -> new Used(rs.getObject("user_id", Long.class))).optional()
                .orElseThrow(() -> new BusinessRuleException("Kod geçersiz, süresi dolmuş veya daha önce kullanılmış. Yeni bir kod iste."))
                .userId();
    }

    /** Küçük harf, boşluk ve tire farkı önemsizdir. */
    private static String hash(String code) {
        String plain = code == null ? "" : code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(plain.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
