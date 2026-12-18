package com.kpssprep.common;

/** İstek geçerli ama mevcut durumla çelişiyor (çakışan oturum, zaten çalışan kronometre...). HTTP 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
