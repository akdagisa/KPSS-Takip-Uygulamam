package com.kpssprep.mockexam;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Net = Doğru - (Yanlış / wrongsPerCorrect).
 * wrongsPerCorrect null ise yanlış cezası yoktur (net = doğru).
 * Saf fonksiyon: DB'ye, Spring'e bağımlı değil -> kolay unit test.
 * Not: Bu bir PUAN hesabı değildir; resmî puanlama ağırlıkları uygulamada bilinçli olarak yoktur.
 */
public final class NetCalculator {

    private NetCalculator() {
    }

    public static BigDecimal net(int correct, int wrong, BigDecimal wrongsPerCorrect) {
        if (correct < 0 || wrong < 0) {
            throw new IllegalArgumentException("Doğru/yanlış negatif olamaz");
        }
        BigDecimal c = BigDecimal.valueOf(correct);
        if (wrongsPerCorrect == null) {
            return c.setScale(2, RoundingMode.HALF_UP);
        }
        if (wrongsPerCorrect.signum() <= 0) {
            throw new IllegalArgumentException("wrongsPerCorrect pozitif olmalı");
        }
        BigDecimal penalty = BigDecimal.valueOf(wrong).divide(wrongsPerCorrect, 4, RoundingMode.HALF_UP);
        return c.subtract(penalty).setScale(2, RoundingMode.HALF_UP);
    }
}
