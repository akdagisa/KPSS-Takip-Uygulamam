package com.kpssprep.mockexam;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NetCalculatorTest {

    @ParameterizedTest(name = "{0}D {1}Y kural={2} -> {3}")
    @CsvSource({
            "30, 8, 4, 28.00",   // 4 yanlış 1 doğruyu götürür
            "30, 0, 4, 30.00",
            "0, 4, 4, -1.00",    // net negatif olabilir
            "10, 3, 4, 9.25",
            "10, 3, 3, 9.00",    // kural değiştirilebilir
            "25, 7, 4, 23.25"
    })
    void computesNetWithPenalty(int correct, int wrong, String rule, String expected) {
        assertThat(NetCalculator.net(correct, wrong, new BigDecimal(rule))).isEqualByComparingTo(expected);
    }

    @Test
    void noPenaltyWhenRuleIsNull() {
        assertThat(NetCalculator.net(12, 50, null)).isEqualByComparingTo("12.00");
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> NetCalculator.net(-1, 0, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NetCalculator.net(1, 0, BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }
}
