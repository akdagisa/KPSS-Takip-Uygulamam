package com.kpssprep.ai;

import com.kpssprep.ai.OllamaDtos.ChatRequest;
import com.kpssprep.ai.OllamaDtos.ChatResponse;
import com.kpssprep.ai.OllamaDtos.Message;
import com.kpssprep.ai.OllamaDtos.TagsResponse;
import com.kpssprep.ai.OllamaDtos.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Ollama HTTP API istemcisi. Bilinçli olarak ek kütüphane (Spring AI vb.) kullanmıyoruz:
 * tek ihtiyacımız iki uç nokta ve böylece istek/yanıtın tam olarak ne olduğu kodda görünür.
 */
@Component
public class OllamaClient {

    private static final Logger log = LoggerFactory.getLogger(OllamaClient.class);

    private final RestClient http;
    private final AiProperties props;

    public OllamaClient(RestClient.Builder builder, AiProperties props) {
        this.props = props;
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Duration.ofSeconds(3));
        rf.setReadTimeout(Duration.ofSeconds(props.timeoutSeconds()));
        // Buffering: gövde tek parça ve Content-Length ile gönderilir (chunked değil) -> proxy/sunucu uyumluluğu.
        this.http = builder.baseUrl(props.baseUrl()).requestFactory(new BufferingClientHttpRequestFactory(rf)).build();
    }

    public record Status(boolean enabled, boolean reachable, String model, boolean modelAvailable,
                         List<String> installedModels, String message) {
    }

    public Status status() {
        if (!props.enabled()) {
            return new Status(false, false, props.model(), false, List.of(), "Yapay zekâ özellikleri ayarlarda kapalı (app.ai.enabled=false).");
        }
        try {
            TagsResponse tags = http.get().uri("/api/tags").retrieve().body(TagsResponse.class);
            List<String> names = tags == null || tags.models() == null ? List.of()
                    : tags.models().stream().map(TagsResponse.ModelInfo::name).toList();
            boolean available = names.stream().anyMatch(this::matchesModel);
            String msg = available ? "Hazır." : "Ollama çalışıyor ama '" + props.model() + "' modeli yüklü değil. Terminalde: ollama pull " + props.model();
            return new Status(true, true, props.model(), available, names, msg);
        } catch (ResourceAccessException e) {
            return new Status(true, false, props.model(), false, List.of(),
                    "Ollama'ya ulaşılamadı (" + props.baseUrl() + "). Ollama uygulamasının açık olduğundan emin ol.");
        } catch (RestClientException e) {
            return new Status(true, false, props.model(), false, List.of(),
                    "Bu adreste Ollama'dan beklenen yanıt alınamadı (" + props.baseUrl() + ").");
        }
    }

    /**
     * @param tools  null değilse model araç çağırabilir
     * @param format null değilse JSON şeması: yanıt bu şemaya uygun JSON olur
     */
    public Message chat(List<Message> messages, List<Tool> tools, Object format, double temperature) {
        if (!props.enabled()) throw new AiUnavailableException("Yapay zekâ özellikleri kapalı.");
        ChatRequest req = new ChatRequest(props.model(), messages, tools, format, false,
                Map.of("temperature", temperature, "num_ctx", props.contextTokens()));
        try {
            ChatResponse res = http.post().uri("/api/chat").body(req).retrieve().body(ChatResponse.class);
            if (res == null || res.message() == null) throw new AiUnavailableException("Modelden boş yanıt geldi.");
            return res.message();
        } catch (ResourceAccessException e) {
            log.warn("Ollama erişilemedi: {}", e.getMessage());
            throw new AiUnavailableException("Ollama'ya ulaşılamadı veya yanıt zaman aşımına uğradı. Ollama açık mı? (" + props.baseUrl() + ")");
        } catch (RestClientResponseException e) {
            String body = e.getResponseBodyAsString();
            if (e.getStatusCode().value() == 404 || body.contains("not found")) {
                throw new AiUnavailableException("'" + props.model() + "' modeli yüklü değil. Terminalde: ollama pull " + props.model());
            }
            log.warn("Ollama hata döndü: {} {}", e.getStatusCode(), body);
            throw new AiUnavailableException("Ollama bir hata döndürdü (" + e.getStatusCode().value() + ").");
        } catch (RestClientException e) {
            // Bağlantı kuruldu ama yanıt okunamadı/bozuk: ham 500 yerine anlaşılır mesaj.
            log.warn("Ollama yanıtı okunamadı: {}", e.getMessage());
            throw new AiUnavailableException("Ollama'dan geçersiz bir yanıt geldi. Ollama'yı yeniden başlatıp tekrar dene.");
        }
    }

    private boolean matchesModel(String installed) {
        String wanted = props.model().contains(":") ? props.model() : props.model() + ":latest";
        return installed.equals(wanted) || installed.equals(props.model());
    }
}
