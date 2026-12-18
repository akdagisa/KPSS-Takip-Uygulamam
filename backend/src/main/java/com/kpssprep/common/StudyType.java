package com.kpssprep.common;

/** Çalışma türü. Hem plan (StudyTask) hem oturum (StudySession) tarafından kullanılır. */
public enum StudyType {
    LEARNING,          // Konu Öğrenme
    PRACTICE,          // Soru Çözümü
    REVIEW,            // Tekrar
    MOCK_EXAM,         // Deneme Sınavı
    MISTAKE_ANALYSIS   // Yanlış Analizi
}
