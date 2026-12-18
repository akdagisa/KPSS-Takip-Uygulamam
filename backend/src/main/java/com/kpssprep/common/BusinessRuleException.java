package com.kpssprep.common;

/** İş kuralı ihlali (bitiş < başlangıç, tamamlanmış görevi taşımak...). HTTP 400. */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
