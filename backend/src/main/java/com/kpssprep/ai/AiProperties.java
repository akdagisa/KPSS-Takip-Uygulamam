package com.kpssprep.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml -> app.ai.*
 * @param enabled     yapay zekâ özellikleri açık mı
 * @param baseUrl     Ollama adresi (varsayılan yerel)
 * @param model       ör. qwen2.5:7b (8 GB RAM için qwen2.5:3b)
 * @param timeoutSeconds ilk istekte model belleğe yüklenirken uzun sürebilir
 * @param contextTokens  modelin bağlam penceresi (num_ctx)
 */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(boolean enabled, String baseUrl, String model, int timeoutSeconds, int contextTokens) {
}
