package com.kpssprep.backup;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

/**
 * Günlük otomatik yedek: app.backup.dir klasörüne kpss-yedek-YYYY-MM-DD.json yazar, en yeni N tanesini tutar.
 * Uygulama açıldığında o güne ait yedek yoksa hemen bir tane alınır (bilgisayar 22:00'de kapalı olabilir).
 * Hata olursa uygulama çalışmaya devam eder; sadece loglanır.
 */
@Component
@ConditionalOnProperty(name = "app.backup.enabled", havingValue = "true", matchIfMissing = true)
public class AutoBackupScheduler {

    private static final Logger log = LoggerFactory.getLogger(AutoBackupScheduler.class);
    private static final String PREFIX = "kpss-yedek-";

    private final BackupService backups;
    private final ObjectMapper json;
    private final Clock clock;
    private final Path dir;
    private final int keep;
    private final ZoneId zone;

    public AutoBackupScheduler(BackupService backups, ObjectMapper json, Clock clock,
                               @Value("${app.backup.dir:./backups}") String dir,
                               @Value("${app.backup.keep:14}") int keep,
                               @Value("${app.backup.zone:Europe/Istanbul}") String zone) {
        this.backups = backups;
        this.json = json;
        this.clock = clock;
        this.dir = Path.of(dir);
        this.keep = keep;
        this.zone = ZoneId.of(zone);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (!Files.exists(fileFor(today()))) runBackup();
    }

    @Scheduled(cron = "${app.backup.cron:0 0 22 * * *}", zone = "${app.backup.zone:Europe/Istanbul}")
    public void runBackup() {
        try {
            Files.createDirectories(dir);
            Path target = fileFor(today());
            Path tmp = dir.resolve(target.getFileName() + ".tmp");
            json.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), backups.export());
            // Önce geçici dosyaya yazıp sonra taşıyoruz: yazma yarıda kalırsa eski yedek bozulmaz.
            Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            prune();
            log.info("Otomatik yedek alındı: {}", target.toAbsolutePath());
        } catch (IOException | RuntimeException e) {
            log.error("Otomatik yedek alınamadı", e);
        }
    }

    private void prune() throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> backupsSorted = files
                    .filter(f -> f.getFileName().toString().startsWith(PREFIX) && f.getFileName().toString().endsWith(".json"))
                    .sorted() // dosya adı tarih içerdiği için alfabetik sıra = kronolojik sıra
                    .toList();
            for (int i = 0; i < backupsSorted.size() - keep; i++) {
                Files.deleteIfExists(backupsSorted.get(i));
            }
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    private Path fileFor(LocalDate d) {
        return dir.resolve(PREFIX + d + ".json");
    }
}
