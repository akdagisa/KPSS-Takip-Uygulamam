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
    private volatile String lastError;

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
            backupNow();
        } catch (IOException | RuntimeException e) {
            lastError = e.getMessage();
            log.error("Otomatik yedek alınamadı", e);
        }
    }

    /** Yedeği alır; hata olursa fırlatır (Ayarlar'daki "Şimdi yedekle" düğmesi sonucu göstermek için). */
    public synchronized Path backupNow() throws IOException {
        Files.createDirectories(dir);
        Path target = fileFor(today());
        Path tmp = dir.resolve(target.getFileName() + ".tmp");
        json.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), backups.export());
        // Önce geçici dosyaya yazıp sonra taşıyoruz: yazma yarıda kalırsa eski yedek bozulmaz.
        try {
            Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            // Google Drive gibi sanal sürücüler atomik taşımayı desteklemeyebilir: normal taşımaya düş.
            Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        prune();
        lastError = null;
        log.info("Otomatik yedek alındı: {}", target.toAbsolutePath());
        return target;
    }

    public record Status(String dir, String lastFile, java.time.Instant lastAt, int count, String lastError) {}

    public Status status() {
        try (Stream<Path> files = Files.exists(dir) ? Files.list(dir) : Stream.empty()) {
            List<Path> list = files.filter(f -> f.getFileName().toString().startsWith(PREFIX)
                    && f.getFileName().toString().endsWith(".json")).sorted().toList();
            Path last = list.isEmpty() ? null : list.getLast();
            java.time.Instant at = last == null ? null : Files.getLastModifiedTime(last).toInstant();
            return new Status(dir.toAbsolutePath().normalize().toString(), last == null ? null : last.getFileName().toString(),
                    at, list.size(), lastError);
        } catch (IOException e) {
            return new Status(dir.toAbsolutePath().normalize().toString(), null, null, 0, e.getMessage());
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
