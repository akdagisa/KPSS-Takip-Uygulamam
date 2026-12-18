package com.kpssprep.backup;

import com.kpssprep.backup.BackupService.ImportResult;
import com.kpssprep.backup.CsvExportService.Dataset;
import com.kpssprep.common.BusinessRuleException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;

@RestController
@RequestMapping("/api")
public class BackupController {

    /** Geri yükleme her şeyi sildiği için istemci bu ifadeyi açıkça göndermek zorunda. */
    static final String CONFIRM_PHRASE = "REPLACE_ALL";

    private final BackupService backups;
    private final CsvExportService csv;
    private final Clock clock;

    public BackupController(BackupService backups, CsvExportService csv, Clock clock) {
        this.backups = backups;
        this.csv = csv;
        this.clock = clock;
    }

    @GetMapping("/export/backup")
    public ResponseEntity<BackupFile> backup() {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, attachment("kpss-yedek-" + LocalDate.now(clock) + ".json"))
                .body(backups.export());
    }

    @GetMapping("/export/csv/{dataset}")
    public ResponseEntity<byte[]> csv(@PathVariable String dataset) {
        Dataset d;
        try {
            d = Dataset.valueOf(dataset.toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("Bilinmeyen veri kümesi: " + dataset + " (sessions, mock-exams, topics)");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment("kpss-" + dataset.toLowerCase(Locale.ROOT) + "-" + LocalDate.now(clock) + ".csv"))
                .body(csv.export(d).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/import/backup")
    public ImportResult restore(@RequestParam(required = false) String confirm, @RequestBody BackupFile file) {
        if (!CONFIRM_PHRASE.equals(confirm)) {
            throw new BusinessRuleException("Geri yükleme mevcut tüm verileri siler. Onaylamak için confirm=" + CONFIRM_PHRASE + " gönderin.");
        }
        try {
            return backups.restore(file);
        } catch (DataIntegrityViolationException e) {
            // restore() tek transaction: buraya gelindiğinde tüm değişiklikler geri alınmıştır.
            throw new BusinessRuleException("Yedek dosyası veritabanı kurallarına uymayan bir kayıt içeriyor; "
                    + "geri yükleme iptal edildi. Hiçbir veri değiştirilmedi.");
        }
    }

    private static String attachment(String filename) {
        return ContentDisposition.attachment().filename(filename).build().toString(); // dosya adları ASCII
    }
}
