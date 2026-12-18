package com.kpssprep.curriculum;

import com.kpssprep.curriculum.SubjectMatcher.Existing;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SubjectMatcherTest {

    private final List<Existing> mine = List.of(
            new Existing(1, "TÜRKÇE (GY)"), new Existing(2, "Matematik-Geometri"), new Existing(3, "Cografya"),
            new Existing(4, "İnkılap Tarihi"));

    @Test
    void buyukKucukHarfAksanVeEkKelimelerOnemsiz() {
        assertThat(SubjectMatcher.match(List.of("türkçe"), mine)).map(Existing::id).contains(1L);
        assertThat(SubjectMatcher.match(List.of("coğrafya"), mine)).map(Existing::id).contains(3L);
        assertThat(SubjectMatcher.match(List.of("tarih", "inkılap"), mine)).map(Existing::id).contains(4L);
    }

    @Test
    void birlesikDersIkiSablonaDaEslesir() {
        assertThat(SubjectMatcher.match(List.of("matematik"), mine)).map(Existing::id).contains(2L);
        assertThat(SubjectMatcher.match(List.of("geometri"), mine)).map(Existing::id).contains(2L);
    }

    @Test
    void eslesmeYoksaBos() {
        assertThat(SubjectMatcher.match(List.of("vatandaşlık", "anayasa"), mine)).isEmpty();
    }

    @Test
    void konuAnahtariBicimFarkiniYokSayar() {
        assertThat(SubjectMatcher.topicKey("Paragrafta  Anlam")).isEqualTo(SubjectMatcher.topicKey("PARAGRAFTA ANLAM"));
        assertThat(SubjectMatcher.topicKey("Türkiye'de Sanayi")).isEqualTo(SubjectMatcher.topicKey("türkiyede sanayi"));
    }
}
