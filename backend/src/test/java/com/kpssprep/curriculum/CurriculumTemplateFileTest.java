package com.kpssprep.curriculum;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Şablon dosyası elle düzenlenir; bozulursa (yazım hatası, tekrar eden konu) burada yakalanır. */
class CurriculumTemplateFileTest {

    @Test
    void kpssSablonuGecerli() {
        CurriculumTemplate t = new CurriculumService(null, null, new ObjectMapper()).load("kpss-lisans-gygk");
        assertThat(t.subjects()).extracting(CurriculumTemplate.SubjectTemplate::name)
                .containsExactly("Türkçe", "Matematik", "Geometri", "Tarih", "Coğrafya", "Vatandaşlık", "Güncel Bilgiler");
        assertThat(t.sources()).isNotEmpty();
        for (var s : t.subjects()) {
            assertThat(s.color()).matches("^#[0-9a-fA-F]{6}$");
            assertThat(s.aliases()).isNotEmpty();
            Set<String> keys = new HashSet<>();
            for (var topic : s.topics()) {
                assertThat(topic.name()).isNotBlank().hasSizeLessThanOrEqualTo(200);
                assertThat(topic.priority()).isNotNull();
                assertThat(keys.add(SubjectMatcher.topicKey(topic.name()))).as("tekrar eden konu: " + topic.name()).isTrue();
            }
        }
    }
}
