package com.kpssprep.common;

/** Dış bir bağımlılık (ör. yerel yapay zekâ sunucusu) kullanılamıyor. HTTP 503. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) {
        super(message);
    }
}
