package com.kpssprep.common;

/** Giriş yapılmış ama bu işlem için yetki yok -> 403. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
