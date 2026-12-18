package com.kpssprep.backup;

import com.kpssprep.common.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BackupValidationTest {

    private static BackupFile file(String app, int version, List<BackupFile.Topic> topics) {
        return new BackupFile(app, version, Instant.now(), "3", new BackupFile.Settings(2028, 360, "Europe/Istanbul", null),
                List.of(new BackupFile.Subject(1, "Türkçe", "#257de0", 0)), topics,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
    }

    private static BackupFile.Topic topic(long subjectId) {
        return new BackupFile.Topic(10, subjectId, "Paragraf", "IN_PROGRESS", "HIGH", null, null, null, null, null, 0, 0, null);
    }

    @Test
    void validFileIsAccepted() {
        assertThatCode(() -> BackupService.validate(file("kpss-prep", 1, List.of(topic(1))))).doesNotThrowAnyException();
    }

    @Test
    void version2FileWithQuotesIsAccepted() {
        BackupFile f = withQuotes(List.of(new BackupFile.Quote(1, "AYET", "Rabbim, ilmimi artır.", "Tâhâ, 20:114", true, true)));
        assertThatCode(() -> BackupService.validate(f)).doesNotThrowAnyException();
    }

    @Test
    void quoteWithUnknownCategoryIsRejected() {
        BackupFile f = withQuotes(List.of(new BackupFile.Quote(1, "SIIR", "metin", "kaynak", false, true)));
        assertThatThrownBy(() -> BackupService.validate(f))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("söz");
    }

    private static BackupFile withQuotes(List<BackupFile.Quote> quotes) {
        BackupFile b = file("kpss-prep", 2, List.of());
        return new BackupFile(b.app(), b.formatVersion(), b.exportedAt(), b.schemaVersion(),
                new BackupFile.Settings(2028, 360, "Europe/Istanbul", "AYET,SOZ"), b.subjects(), b.topics(), b.topicReviews(),
                b.tasks(), b.sessions(), b.examTypes(), b.mockExams(), b.calendarEvents(), b.milestones(), quotes);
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
