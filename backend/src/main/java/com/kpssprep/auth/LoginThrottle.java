package com.kpssprep.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Şifre tahmin denemelerini yavaşlatır: aynı adresten (IP) 5 yanlış denemeden sonra 15 dakika bekletir.
 * Deneme, şifre kontrol edilmeden ÖNCE sayılır; yoksa aynı anda gönderilen yüzlerce istek sınırı aşabilirdi.
 * Bellekte tutulur: uygulama yeniden başlarsa sayaç sıfırlanır.
 */
@Component
public class LoginThrottle {

    static final int MAX_ATTEMPTS = 5;
    static final Duration WAIT = Duration.ofMinutes(15);

    private record Entry(int attempts, Instant until) {
    }

    private final Map<String, Entry> entries = new HashMap<>();
    private final Clock clock;

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Denemeye izin varsa sayar ve true döner; bekleme süresindeyse false. */
    public synchronized boolean tryAcquire(String address) {
        Instant now = clock.instant();
        entries.values().removeIf(e -> !e.until().isAfter(now)); // süresi dolanlar silinir, bellek büyümez
        Entry e = entries.getOrDefault(address, new Entry(0, now));
        if (e.attempts() >= MAX_ATTEMPTS) return false;
        entries.put(address, new Entry(e.attempts() + 1, now.plus(WAIT)));
        return true;
    }

    /** Doğru girişten sonra sayaç sıfırlanır. */
    public synchronized void reset(String address) {
        entries.remove(address);
    }
}
