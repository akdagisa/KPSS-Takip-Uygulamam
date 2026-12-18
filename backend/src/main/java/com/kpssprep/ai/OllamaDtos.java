package com.kpssprep.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/** Ollama /api/chat ve /api/tags istek/yanıt biçimleri (sadece kullandığımız alanlar). */
public final class OllamaDtos {

    private OllamaDtos() {
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(
            String role,
            String content,
            @JsonProperty("tool_calls") List<ToolCall> toolCalls,
            @JsonProperty("tool_name") String toolName
    ) {
        public static Message system(String c) { return new Message("system", c, null, null); }
        public static Message user(String c) { return new Message("user", c, null, null); }
        public static Message assistant(String c) { return new Message("assistant", c, null, null); }
        public static Message tool(String name, String c) { return new Message("tool", c, null, name); }

        public boolean hasToolCalls() {
            return toolCalls != null && !toolCalls.isEmpty();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ToolCall(Function function) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        public record Function(String name, Map<String, Object> arguments) {
        }
    }

    /** Modele tanıtılan araç: ad, açıklama ve parametrelerin JSON şeması. */
    public record Tool(String type, ToolSpec function) {
        public static Tool of(String name, String description, Map<String, Object> parameters) {
            return new Tool("function", new ToolSpec(name, description, parameters));
        }
    }

    public record ToolSpec(String name, String description, Map<String, Object> parameters) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChatRequest(
            String model,
            List<Message> messages,
            List<Tool> tools,
            /** JSON şeması verilirse model çıktıyı bu şemaya uydurmak zorundadır (structured output). */
            Object format,
            boolean stream,
            Map<String, Object> options
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChatResponse(String model, Message message, boolean done) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TagsResponse(List<ModelInfo> models) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        public record ModelInfo(String name) {
        }
    }
}
