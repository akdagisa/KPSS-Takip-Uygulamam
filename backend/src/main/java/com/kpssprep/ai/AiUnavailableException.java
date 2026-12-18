package com.kpssprep.ai;

import com.kpssprep.common.ServiceUnavailableException;

/** Ollama'ya ulaşılamıyor, model yüklü değil veya yapay zekâ kapalı. HTTP 503. */
public class AiUnavailableException extends ServiceUnavailableException {
    public AiUnavailableException(String message) {
        super(message);
    }
}
