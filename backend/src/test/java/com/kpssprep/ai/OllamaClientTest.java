package com.kpssprep.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kpssprep.ai.OllamaDtos.Message;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gerçek HTTP üzerinden: istek gövdesinin Ollama biçimine uygunluğu ve yanıtın doğru okunması. */
class OllamaClientTest {

    HttpServer server;
    AtomicReference<String> lastBody = new AtomicReference<>();
    String chatResponse;
    int chatStatus = 200;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/chat", ex -> {
            lastBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = chatResponse.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(chatStatus, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.createContext("/api/tags", ex -> {
            byte[] out = "{\"models\":[{\"name\":\"qwen2.5:7b\"},{\"name\":\"llama3.1:8b\"}]}".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private OllamaClient client(String model) {
        return new OllamaClient(RestClient.builder(),
                new AiProperties(true, "http://127.0.0.1:" + server.getAddress().getPort(), model, 5, 8192));
    }

    @Test
    void sendsOllamaShapedRequestAndParsesToolCalls() throws Exception {
        chatResponse = """
                {"model":"qwen2.5:7b","done":true,"message":{"role":"assistant","content":"",
                 "tool_calls":[{"function":{"name":"get_report","arguments":{"period":"weekly","offset":-1}}}]}}""";
        Message reply = client("qwen2.5:7b").chat(List.of(Message.system("s"), Message.user("Geçen hafta nasıldı?")),
                List.of(OllamaDtos.Tool.of("get_report", "rapor", java.util.Map.of("type", "object"))), null, 0.3);

        assertThat(reply.hasToolCalls()).isTrue();
        assertThat(reply.toolCalls().getFirst().function().name()).isEqualTo("get_report");
        assertThat(reply.toolCalls().getFirst().function().arguments()).containsEntry("offset", -1);

        JsonNode sent = new ObjectMapper().readTree(lastBody.get());
        assertThat(sent.get("model").asText()).isEqualTo("qwen2.5:7b");
        assertThat(sent.get("stream").asBoolean()).isFalse();
        assertThat(sent.get("tools").get(0).get("type").asText()).isEqualTo("function");
        assertThat(sent.get("tools").get(0).get("function").get("name").asText()).isEqualTo("get_report");
        assertThat(sent.get("messages").get(1).get("content").asText()).isEqualTo("Geçen hafta nasıldı?");
        assertThat(sent.has("format")).isFalse();              // null alanlar gönderilmez
        assertThat(sent.get("messages").get(0).has("tool_calls")).isFalse();
    }

    @Test
    void modelNotPulledGivesActionableMessage() {
        chatStatus = 404;
        chatResponse = "{\"error\":\"model \\\"qwen2.5:7b\\\" not found, try pulling it first\"}";
        assertThatThrownBy(() -> client("qwen2.5:7b").chat(List.of(Message.user("x")), null, null, 0))
                .isInstanceOf(AiUnavailableException.class).hasMessageContaining("ollama pull qwen2.5:7b");
    }

    @Test
    void unreachableServerGivesActionableMessage() {
        OllamaClient c = new OllamaClient(RestClient.builder(), new AiProperties(true, "http://127.0.0.1:1", "m", 2, 8192));
        assertThatThrownBy(() -> c.chat(List.of(Message.user("x")), null, null, 0))
                .isInstanceOf(AiUnavailableException.class).hasMessageContaining("Ollama açık mı");
        assertThat(c.status().reachable()).isFalse();
    }

    @Test
    void sendsContentLengthNotChunked() {
        AtomicReference<String> headers = new AtomicReference<>();
        server.removeContext("/api/chat");
        server.createContext("/api/chat", ex -> {
            headers.set(ex.getRequestHeaders().getFirst("Content-Length") + "|" + ex.getRequestHeaders().getFirst("Transfer-encoding"));
            ex.getRequestBody().readAllBytes();
            byte[] out = "{\"message\":{\"role\":\"assistant\",\"content\":\"ok\"},\"done\":true}".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        client("qwen2.5:7b").chat(List.of(Message.user("x")), null, null, 0);
        assertThat(headers.get()).doesNotEndWith("chunked").doesNotStartWith("null");
    }

    @Test
    void brokenResponseBecomesFriendly503() {
        server.removeContext("/api/chat");
        server.createContext("/api/chat", ex -> ex.close()); // yanıt vermeden bağlantıyı kapat
        assertThatThrownBy(() -> client("qwen2.5:7b").chat(List.of(Message.user("x")), null, null, 0))
                .isInstanceOf(AiUnavailableException.class);
    }

    @Test
    void statusDetectsInstalledModel() {
        assertThat(client("qwen2.5:7b").status().modelAvailable()).isTrue();
        var missing = client("qwen2.5:3b").status();
        assertThat(missing.reachable()).isTrue();
        assertThat(missing.modelAvailable()).isFalse();
        assertThat(missing.message()).contains("ollama pull qwen2.5:3b");
    }
}
