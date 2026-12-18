package com.kpssprep.backup;

import com.kpssprep.common.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BackupValidationTest {

    private static BackupFile file(String app, int version, List<BackupFile.Topic> topics) {
        return new BackupFile(app, version, Instant.now(), "3", new BackupFile.Settings(2028, 360, "Europe/Istanbul"),
                List.of(new BackupFile.Subject(1, "Türkçe", "#257de0", 0)), topics,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private static BackupFile.Topic topic(long subjectId) {
        return new BackupFile.Topic(10, subjectId, "Paragraf", "IN_PROGRESS", "HIGH", null, null, null, null, null, 0, 0, null);
    }

    @Test
    void validFileIsAccepted() {
        assertThatCode(() -> BackupService.validate(file("kpss-prep", 1, List.of(topic(1))))).doesNotThrowAnyException();
    }

    @Test
    void foreignFileIsRejected() {
        assertThatThrownBy(() -> BackupService.validate(file("baska-uygulama", 1, List.of())))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("yedeği değil");
    }

    @Test
    void unknownVersionIsRejected() {
        assertThatThrownBy(() -> BackupService.validate(file("kpss-prep", 99, List.of())))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("sürüm");
    }

    @Test
    void danglingReferenceIsRejectedBeforeAnythingIsDeleted() {
        assertThatThrownBy(() -> BackupService.validate(file("kpss-prep", 1, List.of(topic(999)))))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Hiçbir veri değiştirilmedi");
    }
}
