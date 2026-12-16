package com.smart.sport.integration;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class GeminiEmbeddingClient {

    private static final String MODEL = "models/gemini-embedding-001";

    private final RestClient http = HttpClients.create("https://generativelanguage.googleapis.com/v1beta");
    private final String apiKey;

    public GeminiEmbeddingClient(@Value("${GEMINI_API_KEY:}") String apiKey) {
        this.apiKey = apiKey;
    }

    record Embedding(float[] values) {
    }

    record EmbedResponse(Embedding embedding) {
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    public float[] embed(String text) {
        if (!isConfigured()) {
            throw new IllegalStateException("GEMINI_API_KEY chua duoc cau hinh");
        }
        EmbedResponse response = http.post()
                .uri("/" + MODEL + ":embedContent")
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("model", MODEL, "content", Map.of("parts", List.of(Map.of("text", text)))))
                .retrieve()
                .body(EmbedResponse.class);
        if (response == null || response.embedding() == null || response.embedding().values() == null) {
            throw new IllegalStateException("Gemini khong tra ve vector");
        }
        return response.embedding().values();
    }
}
