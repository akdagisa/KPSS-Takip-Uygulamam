package com.kpssprep.cloud;

import com.kpssprep.backup.AutoBackupScheduler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;

/**
 * Yalnızca KPSS-Bulut.bat kullanır (app.cloud.migrate=true): yedek alır, veriyi hedefe kopyalar ve programı kapatır.
 * Hedefin adresi ve şifresi ortam değişkeniyle gelir; komut satırında görünmez ve loglanmaz.
 */
@Component
@ConditionalOnProperty(name = "app.cloud.migrate", havingValue = "true")
public class CloudMigrationRunner implements ApplicationRunner {

    private final CloudMigration migration;
    private final ObjectProvider<AutoBackupScheduler> backup;
    private final ConfigurableApplicationContext context;

    public CloudMigrationRunner(CloudMigration migration, ObjectProvider<AutoBackupScheduler> backup, ConfigurableApplicationContext context) {
        this.migration = migration;
        this.backup = backup;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        int code = 0;
        try {
            System.out.println("Yedek dosyası: " + backup.getObject().backupNow().toAbsolutePath().normalize());
            CloudMigration.Result r = migration.copyTo(new DriverManagerDataSource(
                    System.getenv("KPSS_HEDEF_URL"), System.getenv("KPSS_HEDEF_KULLANICI"), System.getenv("KPSS_HEDEF_SIFRE")));
            System.out.println((r.alreadyThere() ? "Bulutta zaten aynı veri var: " : "Kopyalandı ve birebir karşılaştırıldı: ") + r.counts());
        } catch (Exception e) {
            System.err.println("HATA: " + e.getMessage());
            code = 1;
        }
        int exit = code;
        System.exit(SpringApplication.exit(context, () -> exit));
    }
}
