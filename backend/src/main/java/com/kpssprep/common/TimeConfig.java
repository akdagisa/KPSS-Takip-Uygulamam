package com.kpssprep.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * "Şu an" bilgisini doğrudan Instant.now() yerine Clock bean'inden alıyoruz.
 * Böylece testlerde zamanı sabitleyebiliriz (ör. "bu hafta" hesabı her gün aynı sonucu verir).
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
