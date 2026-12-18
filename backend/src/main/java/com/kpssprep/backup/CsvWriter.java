package com.kpssprep.backup;

import java.util.List;

/**
 * Excel uyumlu CSV üretici.
 *  - Ayırıcı ';' (Türkçe Excel'in liste ayırıcısı), UTF-8 + BOM (Türkçe karakterler bozulmasın).
 *  - CSV/formula injection koruması: '=', '+', '-', '@', TAB veya CR ile başlayan METİN hücrelerinin başına
 *    tek tırnak eklenir; aksi halde Excel hücreyi formül olarak çalıştırabilir (OWASP önerisi).
 *    Sayısal hücreler (ör. negatif net -1,5) formül sayılmaz, olduğu gibi yazılır.
 *  - Ondalık ayırıcı virgül: Türkçe Excel "7.75"i sayı olarak değil metin/tarih olarak okur.
 */
public final class CsvWriter {

    public static final String BOM = "\uFEFF";
    private static final char SEP = ';';

    private final StringBuilder sb = new StringBuilder(BOM);

    public CsvWriter row(List<?> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(SEP);
            sb.append(cell(cells.get(i)));
        }
        sb.append("\r\n");
        return this;
    }

    public String build() {
        return sb.toString();
    }

    static String cell(Object value) {
        if (value == null) return "";
        if (value instanceof java.math.BigDecimal d) return d.toPlainString().replace('.', ',');
        if (value instanceof Double || value instanceof Float) return value.toString().replace('.', ',');
        if (value instanceof Number n) return n.toString();
        String s = value.toString();
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        boolean quote = s.indexOf(SEP) >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        return quote ? '"' + s.replace("\"", "\"\"") + '"' : s;
    }
}
