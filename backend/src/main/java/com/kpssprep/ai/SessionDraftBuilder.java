package com.kpssprep.ai;

import com.kpssprep.ai.QuickLogDtos.CatalogSubject;
import com.kpssprep.ai.QuickLogDtos.CatalogTopic;
import com.kpssprep.ai.QuickLogDtos.LlmExtraction;
import com.kpssprep.ai.QuickLogDtos.SessionDraft;
import com.kpssprep.common.StudyType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Modelin çıkardığı ham alanları DETERMİNİSTİK kurallarla doğrulanmış bir taslağa çevirir.
 * Model ders/konu adı "uydurabilir" veya saatleri tutarsız verebilir: buradaki her karar test edilebilir koddur,
 * belirsiz her durum kullanıcıya uyarı olarak gösterilir.
 */
public final class SessionDraftBuilder {

    static final LocalTime DEFAULT_START = LocalTime.of(19, 0);
    static final int MAX_MINUTES = 16 * 60;

    private SessionDraftBuilder() {
    }

    public static SessionDraft build(LlmExtraction x, List<CatalogSubject> subjects, List<CatalogTopic> topics, LocalDateTime now) {
        List<String> warnings = new ArrayList<>();

        // ---- ders / konu eşleme (önce konu: konu dersi de belirler)
        Optional<CatalogSubject> subject = best(subjects, CatalogSubject::subjectName, x.subject());
        List<CatalogTopic> topicPool = subject.map(s -> topics.stream().filter(t -> t.subjectId() == s.subjectId()).toList())
                .filter(l -> !l.isEmpty()).orElse(topics);
        Optional<CatalogTopic> topic = best(topicPool, CatalogTopic::topicName, x.topic());
        if (topic.isEmpty() && subject.isPresent()) topic = best(topics, CatalogTopic::topicName, x.topic());

        Long subjectId = null, topicId = null;
        String subjectName = null, topicName = null;
        if (topic.isPresent()) {
            topicId = topic.get().topicId();
            topicName = topic.get().topicName();
            subjectId = topic.get().subjectId();
            subjectName = topic.get().subjectName();
            if (subject.isPresent() && subject.get().subjectId() != subjectId) {
                warnings.add("\"" + topicName + "\" konusu " + subjectName + " dersinde; ders buna göre seçildi.");
            }
        } else if (subject.isPresent()) {
            subjectId = subject.get().subjectId();
            subjectName = subject.get().subjectName();
        }
        if (notBlank(x.subject()) && subject.isEmpty() && topic.isEmpty()) {
            warnings.add("\"" + x.subject() + "\" adında bir ders bulunamadı; dersi elle seç.");
        }
        if (notBlank(x.topic()) && topic.isEmpty()) {
            warnings.add("\"" + x.topic() + "\" adında bir konu bulunamadı; konuyu elle seç veya önce Dersler sayfasından ekle.");
        }

        // ---- tarih
        LocalDate today = now.toLocalDate();
        LocalDate date = today;
        if (notBlank(x.date())) {
            try {
                date = LocalDate.parse(x.date().trim());
            } catch (DateTimeParseException e) {
                warnings.add("Tarih anlaşılamadı (\"" + x.date() + "\"); bugün kabul edildi.");
            }
        }
        if (date.isAfter(today)) {
            warnings.add("Gelecek bir tarih algılandı; çalışma kaydı geçmişe ait olmalı. Bugün kabul edildi.");
            date = today;
        }

        // ---- saatler ve süre
        LocalTime start = time(x.startTime(), warnings);
        LocalTime end = time(x.endTime(), warnings);
        Integer duration = positive(x.durationMinutes());
        if (duration != null && duration > MAX_MINUTES) {
            warnings.add("Süre çok uzun görünüyor (" + duration + " dk); kontrol et.");
        }
        if (start != null && end != null) {
            if (!end.isAfter(start)) {
                warnings.add("Bitiş saati başlangıçtan önce görünüyor; saatleri kontrol et.");
            }
        } else if (start != null && duration != null) {
            end = start.plusMinutes(duration);
        } else if (end != null && duration != null) {
            start = end.minusMinutes(duration);
        } else if (duration != null) {
            if (date.equals(today)) {
                end = now.toLocalTime().truncatedTo(ChronoUnit.MINUTES);
                start = end.minusMinutes(duration);
                if (start.isAfter(end)) { // gece yarısını geçti
                    start = LocalTime.MIDNIGHT;
                    warnings.add("Süre bugünün başına sığmıyor; başlangıç 00:00 yapıldı, kontrol et.");
                }
                warnings.add("Saat belirtilmediği için oturumun şimdi bittiği varsayıldı.");
            } else {
                start = DEFAULT_START;
                end = start.plusMinutes(duration);
                warnings.add("Saat belirtilmediği için " + DEFAULT_START + " başlangıç varsayıldı; kontrol et.");
            }
        } else {
            warnings.add("Süre veya saat anlaşılamadı; başlangıç ve bitişi elle gir.");
        }

        // ---- sorular
        Integer c = nonNegative(x.correct()), w = nonNegative(x.wrong()), b = nonNegative(x.blank());
        Integer solved = nonNegative(x.questionsSolved());
        int answered = (c == null ? 0 : c) + (w == null ? 0 : w) + (b == null ? 0 : b);
        if (solved != null && answered > solved) {
            warnings.add("Doğru + yanlış + boş (" + answered + ") çözülen sorudan (" + solved + ") fazla; çözülen soru boş bırakıldı.");
            solved = null;
        }
        if (solved != null && c != null && w == null && b == null && solved > c) {
            w = solved - c; // "30 soruda 24 doğru" -> kalanlar yanlış/boş ayrımı bilinmiyor
            warnings.add("Yanlış/boş ayrımı belirtilmedi; kalan " + w + " soru yanlış kabul edildi, gerekirse düzelt.");
        }

        // ---- çalışma türü
        StudyType type = parseType(x.studyType());
        if (type == null) type = (solved != null || c != null) ? StudyType.PRACTICE : StudyType.LEARNING;

        Integer rating = x.selfRating() != null && x.selfRating() >= 1 && x.selfRating() <= 5 ? x.selfRating() : null;
        int breaks = x.breakMinutes() != null && x.breakMinutes() > 0 ? x.breakMinutes() : 0;

        return new SessionDraft(subjectId, subjectName, topicId, topicName, date, start, end, breaks, type,
                solved, c, w, b, rating, notBlank(x.notes()) ? x.notes().trim() : null, warnings);
    }

    private static <T> Optional<T> best(List<T> items, java.util.function.Function<T, String> name, String query) {
        if (!notBlank(query)) return Optional.empty();
        return items.stream()
                .filter(i -> TextMatch.score(name.apply(i), query) > 0)
                .max(Comparator.comparingInt((T i) -> TextMatch.score(name.apply(i), query))
                        .thenComparingInt(i -> -name.apply(i).length()));
    }

    private static LocalTime time(String s, List<String> warnings) {
        if (!notBlank(s)) return null;
        try {
            return LocalTime.parse(s.trim().length() == 4 ? "0" + s.trim() : s.trim());
        } catch (DateTimeParseException e) {
            warnings.add("Saat anlaşılamadı (\"" + s + "\").");
            return null;
        }
    }

    private static StudyType parseType(String s) {
        if (!notBlank(s)) return null;
        try {
            return StudyType.valueOf(s.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Integer positive(Integer v) {
        return v != null && v > 0 ? v : null;
    }

    private static Integer nonNegative(Integer v) {
        return v != null && v >= 0 ? v : null;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank() && !"null".equalsIgnoreCase(s.trim());
    }
}
