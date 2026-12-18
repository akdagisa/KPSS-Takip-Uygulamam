package com.kpssprep.backup;

import com.kpssprep.common.ServiceUnavailableException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/** Ayarlar → Yedekleme: otomatik yedeğin nereye yazıldığını göster, istenince hemen yedek al. */
@RestController
@RequestMapping("/api/backup/auto")
public class AutoBackupController {

    private final ObjectProvider<AutoBackupScheduler> scheduler;

    public AutoBackupController(ObjectProvider<AutoBackupScheduler> scheduler) {
        this.scheduler = scheduler;
    }

    /** Otomatik yedek kapalıysa (app.backup.enabled=false) gövdesiz 204 döner. */
    @GetMapping
    public AutoBackupScheduler.Status status() {
        AutoBackupScheduler s = scheduler.getIfAvailable();
        return s == null ? null : s.status();
    }

    @PostMapping("/run")
    public AutoBackupScheduler.Status runNow() {
        AutoBackupScheduler s = scheduler.getIfAvailable();
        if (s == null) {
            throw new ServiceUnavailableException("Otomatik yedekleme kapalı.");
        }
        try {
            s.backupNow();
        } catch (IOException | RuntimeException e) {
            throw new ServiceUnavailableException("Yedek klasörüne yazılamadı: " + e.getMessage());
        }
        return s.status();
    }
}
