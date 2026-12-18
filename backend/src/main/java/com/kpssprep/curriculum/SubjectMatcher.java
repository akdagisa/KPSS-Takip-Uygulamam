package com.kpssprep.curriculum;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Şablondaki dersi kullanıcının mevcut dersleriyle eşleştirir. Saf fonksiyon, kolay test edilir.
 *
 * <p>Kullanıcı dersini "Türkçe", "TÜRKÇE (GY)" ya da "Matematik-Geometri" diye adlandırmış olabilir.
 * Bu yüzden adlar sadeleştirilir (Türkçe küçük harf, aksan ve işaretler atılır) ve şablonun takma
 * adlarından biri ders adının İÇİNDE geçiyorsa eşleşme sayılır.
 */
final class SubjectMatcher {

    private static final Locale TR = Locale.forLanguageTag("tr");

    private SubjectMatcher() {
    }

    record Existing(long id, String name) {}

    static Optional<Existing> match(List<String> aliases, List<Existing> existing) {
        for (Existing e : existing) {
            String name = normalize(e.name());
            if (aliases.stream().map(SubjectMatcher::normalize).anyMatch(name::contains)) {
                return Optional.of(e);
            }
        }
        return Optional.empty();
    }

    /** "TÜRKÇE (GY)" → "turkcegy"; "Coğrafya" → "cografya". */
    static String normalize(String s) {
        String lower = s.toLowerCase(TR).replace('ı', 'i');
        String noAccents = Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.replaceAll("[^a-z0-9]", "");
    }

    /** Konu adlarını karşılaştırmak için: büyük/küçük harf ve boşluk farkı önemsiz. */
    static String topicKey(String s) {
        return normalize(s);
    }
}
