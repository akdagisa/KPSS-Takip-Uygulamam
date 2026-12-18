package com.kpssprep.motivation;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

class QuoteCategoriesTest {

    @Test
    void metinKumeyeVeGeriDonusur() {
        assertThat(QuoteService.parse("AYET, SOZ")).containsExactlyInAnyOrder(QuoteCategory.AYET, QuoteCategory.SOZ);
        assertThat(QuoteService.format(EnumSet.of(QuoteCategory.ATASOZU, QuoteCategory.AYET))).isEqualTo("AYET,ATASOZU");
    }

    @Test
    void bosVeBozukDegerlerGuvenle() {
        assertThat(QuoteService.parse("")).isEmpty();
        assertThat(QuoteService.parse(null)).isEmpty();
        assertThat(QuoteService.parse("AYET,SIIR")).containsExactly(QuoteCategory.AYET);
    }
}
