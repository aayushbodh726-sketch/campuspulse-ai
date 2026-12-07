package com.campuspulse.service;

import com.campuspulse.exception.UpstreamServiceException;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RestClientGeminiGateway implements GeminiGateway {

    private static final Logger log = LoggerFactory.getLogger(RestClientGeminiGateway.class);
    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public RestClientGeminiGateway(
            RestClient.Builder restClientBuilder,
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-4-hydrogen}") String model,
            @Value("${app.gemini.timeout-ms:25000}") int timeoutMs
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(Math.max(5000, timeoutMs));

        this.restClient = restClientBuilder
                .baseUrl(GEMINI_BASE_URL)
                .requestFactory(requestFactory)
                .build();
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = (model != null && !model.isBlank()) ? model.trim() : "gemini-4-hydrogen";
    }

    @Override
    public GeminiResult generateContent(String systemInstruction, List<GeminiTurn> contents) {
        if (apiKey.isBlank() || "MY_GEMINI_API_KEY".equals(apiKey)) {
            throw new UpstreamServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Gemini AI assistant is not configured on the server. Set GEMINI_API_KEY in the backend environment."
            );
        }

        Map<String, Object> body = new LinkedHashMap<>();
        if (systemInstruction != null && !systemInstruction.isBlank()) {
            body.put("systemInstruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction))
            ));
        }

        List<Map<String, Object>> formattedContents = contents.stream()
                .map(turn -> Map.<String, Object>of(
                        "role", "model".equalsIgnoreCase(turn.role()) ? "model" : "user",
                        "parts", List.of(Map.of("text", turn.text()))
                ))
                .toList();
        body.put("contents", formattedContents);

        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                JsonNode response = restClient.post()
                        .uri("/models/{model}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .header("User-Agent", "aistudio-build")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);

                String text = extractText(response);
                if (text == null || text.isBlank()) {
                    throw new UpstreamServiceException(
                            HttpStatus.BAD_GATEWAY,
                            "The AI service returned an empty response. Please try rephrasing your question."
                    );
                }
                return new GeminiResult(text.trim(), model);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                log.warn("Gemini API returned HTTP {} (attempt {}/{}): {}",
                        status, attempt, maxAttempts, ex.getResponseBodyAsString());

                if ((status == 429 || status == 502 || status == 503) && attempt < maxAttempts) {
                    sleepQuietly(600L);
                    continue;
                }

                if (status == 429) {
                    throw new UpstreamServiceException(
                            HttpStatus.TOO_MANY_REQUESTS,
                            "AI service rate quota reached. Please wait a moment and try again."
                    );
                }
                if (status == 400 || status == 401 || status == 403) {
                    throw new UpstreamServiceException(
                            HttpStatus.BAD_GATEWAY,
                            "Gemini AI credentials or request configuration were rejected by the upstream service."
                    );
                }
                throw new UpstreamServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "Unable to reach the Gemini AI service right now. Please try again shortly."
                );
            } catch (UpstreamServiceException ex) {
                throw ex;
            } catch (Exception ex) {
                log.error("Unexpected error calling Gemini API: {}", ex.getMessage());
                if (attempt < maxAttempts) {
                    sleepQuietly(500L);
                    continue;
                }
                throw new UpstreamServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "The AI assistant is temporarily unavailable. Please try again shortly."
                );
            }
        }

        throw new UpstreamServiceException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The AI assistant is temporarily unavailable."
        );
    }

    private String extractText(JsonNode response) {
        if (response == null) {
            return null;
        }
        JsonNode candidates = response.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            return null;
        }
        JsonNode parts = candidates.get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (JsonNode part : parts) {
            String chunk = part.path("text").asText(null);
            if (chunk != null) {
                sb.append(chunk);
            }
        }
        return sb.toString();
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
