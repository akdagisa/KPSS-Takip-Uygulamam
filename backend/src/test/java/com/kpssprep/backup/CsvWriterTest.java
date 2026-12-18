package com.kpssprep.backup;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {

    @Test
    void formulaInjectionIsNeutralized() {
        assertThat(CsvWriter.cell("=HYPERLINK(\"http://kotu.site\")")).isEqualTo("\"'=HYPERLINK(\"\"http://kotu.site\"\")\"");
        assertThat(CsvWriter.cell("+90 555")).isEqualTo("'+90 555");
        assertThat(CsvWriter.cell("@SUM(A1)")).isEqualTo("'@SUM(A1)");
        assertThat(CsvWriter.cell("-çok önemli")).isEqualTo("'-çok önemli");
    }

    @Test
    void numbersAreNotAltered() {
        assertThat(CsvWriter.cell(new BigDecimal("-1.50"))).isEqualTo("-1,50"); // negatif net formül değildir; ondalık virgül
        assertThat(CsvWriter.cell(42)).isEqualTo("42");
    }

    @Test
    void separatorsQuotesAndNewlinesAreQuoted() {
        assertThat(CsvWriter.cell("a;b")).isEqualTo("\"a;b\"");
        assertThat(CsvWriter.cell("\"tırnak\"")).isEqualTo("\"\"\"tırnak\"\"\"");
        assertThat(CsvWriter.cell("iki\nsatır")).isEqualTo("\"iki\nsatır\"");
        assertThat(CsvWriter.cell(null)).isEmpty();
    }

    @Test
    void outputStartsWithBomAndUsesCrlf() {
        String out = new CsvWriter().row(List.of("Ders", "Konu")).row(Arrays.asList("Türkçe", null)).build();
        assertThat(out).isEqualTo(CsvWriter.BOM + "Ders;Konu\r\nTürkçe;\r\n");
    }
}
