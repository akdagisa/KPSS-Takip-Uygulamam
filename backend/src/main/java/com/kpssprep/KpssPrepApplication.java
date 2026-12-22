package com.kpssprep;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/** Spring'in açılışta ürettiği geçici "user" hesabı kapalı: giriş bilgisi yalnızca app_user tablosundan gelir. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class KpssPrepApplication {
    public static void main(String[] args) {
        SpringApplication.run(KpssPrepApplication.class, args);
    }
}
