package com.kpssprep.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Yalnızca KPSS-Sifre.bat kullanır (app.auth.setup=true): giriş bilgilerini kaydeder ve programı kapatır.
 * Web'den ulaşılan bir "ilk kurulum" sayfası bilerek yok: internete açık adreste senden önce davranan biri kullanabilirdi.
 * Şifre ortam değişkeniyle gelir; komut satırı işlem listesinde göründüğü için oraya yazılmaz.
 * Base64 yalnızca taşıma biçimidir (şifreleme değil): "ç, ş, ı" gibi harfler programlar arasında bozulmasın diye.
 */
@Component
@ConditionalOnProperty(name = "app.auth.setup", havingValue = "true")
public class CredentialSetup implements ApplicationRunner {

    private final AccountService accounts;
    private final ConfigurableApplicationContext context;

    public CredentialSetup(AccountService accounts, ConfigurableApplicationContext context) {
        this.accounts = accounts;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        int code = 0;
        try {
            accounts.setCredentials(System.getenv("KPSS_KULLANICI"), password());
        } catch (RuntimeException e) {
            System.err.println("HATA: " + e.getMessage());
            code = 1;
        }
        int exit = code;
        System.exit(SpringApplication.exit(context, () -> exit));
    }

    private static String password() {
        String encoded = System.getenv("KPSS_SIFRE_B64");
        return encoded == null ? null : new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
    }
}
