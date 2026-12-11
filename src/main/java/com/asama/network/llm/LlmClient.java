package com.asama.network.llm;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal Gemini REST client (embedContent + generateContent) built on Spring RestClient.
 * It only knows HTTP; deciding WHEN to use it, and what to do on failure, belongs to its callers.
 *
 * The API key travels in the x-goog-api-key header, not the URL, so it never lands in access logs.
 * To use an OpenAI-compatible endpoint instead, only the two request/response shapes below change.
 */
@Component
public class LlmClient {

    private final RestClient http;
    private final String apiKey;
    private final String embeddingModel;
    private final String chatModel;
    private final int embeddingDimensions;

    public LlmClient(@Value("${asama.llm.api-key:}") String apiKey,
                     @Value("${asama.llm.base-url}") String baseUrl,
                     @Value("${asama.llm.embedding-model}") String embeddingModel,
                     @Value("${asama.llm.chat-model}") String chatModel,
                     @Value("${asama.llm.embedding-dimensions:768}") int embeddingDimensions) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.embeddingModel = embeddingModel;
        this.chatModel = chatModel;
        this.embeddingDimensions = embeddingDimensions;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);   // fail fast: callers fall back to the local provider
        factory.setReadTimeout(20_000);
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /** Blank key means "zero-key mode": callers must use their deterministic local fallback. */
    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    public double[] embed(String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", "models/" + embeddingModel);
        body.put("content", Map.of("parts", List.of(Map.of("text", text))));
        if (embeddingDimensions > 0) body.put("outputDimensionality", embeddingDimensions);

        JsonNode values = post("/models/{m}:embedContent", embeddingModel, body).path("embedding").path("values");
        if (!values.isArray() || values.isEmpty()) {
            throw new IllegalStateException("Embedding response contained no vector");
        }
        double[] vector = new double[values.size()];
        for (int i = 0; i < vector.length; i++) vector[i] = values.get(i).asDouble();
        return vector;
    }

    /** Returns the model's raw text; callers ask for JSON and parse it. */
    public String generateJson(String systemInstruction, String userContent) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemInstruction))));
        body.put("contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userContent)))));
        body.put("generationConfig", Map.of(
                "temperature", 0.3,
                "maxOutputTokens", 1024,   // generous: newer models may spend part of the budget on reasoning
                "responseMimeType", "application/json"));

        JsonNode response = post("/models/{m}:generateContent", chatModel, body);
        return response.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
    }

    private JsonNode post(String uriTemplate, String model, Object body) {
        return http.post()
                .uri(uriTemplate, model)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
    }
}
