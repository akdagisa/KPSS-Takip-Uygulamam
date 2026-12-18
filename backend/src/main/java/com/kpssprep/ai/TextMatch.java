package com.kpssprep.ai;

import java.util.Locale;

/** Türkçe metinleri karşılaştırmak için normalleştirme ("Oran-Orantı" ~ "oran orantı" ~ "ORAN ORANTI"). */
public final class TextMatch {

    private static final Locale TR = Locale.forLanguageTag("tr-TR");

    private TextMatch() {
    }

    public static String normalize(String s) {
        if (s == null) return "";
        String lower = s.toLowerCase(TR)
                .replace('ç', 'c').replace('ğ', 'g').replace('ı', 'i').replace('ö', 'o').replace('ş', 's').replace('ü', 'u')
                .replace('â', 'a').replace('î', 'i').replace('û', 'u');
        return lower.replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** 2 = birebir, 1 = biri diğerini içeriyor (en az 4 harf), 0 = eşleşme yok. */
    public static int score(String candidate, String query) {
        String a = normalize(candidate);
        String b = normalize(query);
        if (a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b)) return 2;
        if (Math.min(a.length(), b.length()) >= 4 && (a.contains(b) || b.contains(a))) return 1;
        return 0;
    }
}
