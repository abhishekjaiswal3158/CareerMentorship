package com.ats.resumes.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.*;

@Service
@Slf4j
public class LlmClientService {

    private final AiProperties aiProperties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public LlmClientService(AiProperties aiProperties, ObjectMapper objectMapper) {
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(3000));
        factory.setReadTimeout(Duration.ofMillis(aiProperties.getTimeoutMs()));

        this.restClient = RestClient.builder()
            .requestFactory(factory)
            .build();
    }

    public Optional<String> generate(String systemPrompt, String userPrompt) {
        if (!aiProperties.isEnabled()) {
            return Optional.empty();
        }

        String provider = resolveProvider();
        if ("DISABLED".equalsIgnoreCase(provider)) {
            return Optional.empty();
        }

        try {
            return switch (provider.toUpperCase(Locale.ROOT)) {
                case "GEMINI" -> callGemini(systemPrompt, userPrompt);
                case "OPENAI" -> callOpenAi(systemPrompt, userPrompt);
                case "OLLAMA" -> callOllama(systemPrompt, userPrompt);
                default -> Optional.empty();
            };
        } catch (Exception e) {
            log.warn("LLM Tier 2 call failed with provider {}. Falling back to Tier 1 heuristic rewrites. Error: {}", provider, e.getMessage());
            return Optional.empty();
        }
    }

    public String resolveProvider() {
        String configured = aiProperties.getProvider();
        if ("AUTO".equalsIgnoreCase(configured)) {
            if (aiProperties.getApiKey() != null && !aiProperties.getApiKey().isBlank()) {
                if (aiProperties.getApiKey().startsWith("AIza")) {
                    return "GEMINI";
                }
                return "OPENAI";
            }
            return "DISABLED";
        }
        return configured;
    }

    private Optional<String> callGemini(String systemPrompt, String userPrompt) {
        String apiKey = aiProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }

        String model = aiProperties.getModel() != null && !aiProperties.getModel().isBlank()
            ? aiProperties.getModel() : "gemini-1.5-flash";

        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey;

        Map<String, Object> textPart = Map.of("text", systemPrompt + "\n\n" + userPrompt);
        Map<String, Object> content = Map.of("parts", List.of(textPart));
        Map<String, Object> body = Map.of(
            "contents", List.of(content),
            "generationConfig", Map.of("temperature", 0.2, "responseMimeType", "application/json")
        );

        String response = restClient.post()
            .uri(url)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(String.class);

        return extractGeminiText(response);
    }

    private Optional<String> callOpenAi(String systemPrompt, String userPrompt) {
        String apiKey = aiProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }

        String baseUrl = aiProperties.getBaseUrl() != null && !aiProperties.getBaseUrl().isBlank()
            ? aiProperties.getBaseUrl() : "https://api.openai.com/v1/chat/completions";

        String model = aiProperties.getModel() != null && !aiProperties.getModel().isBlank()
            ? aiProperties.getModel() : "gpt-4o-mini";

        List<Map<String, String>> messages = List.of(
            Map.of("role", "system", "content", systemPrompt),
            Map.of("role", "user", "content", userPrompt)
        );

        Map<String, Object> body = Map.of(
            "model", model,
            "messages", messages,
            "temperature", 0.2,
            "response_format", Map.of("type", "json_object")
        );

        String response = restClient.post()
            .uri(baseUrl)
            .header("Authorization", "Bearer " + apiKey)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(String.class);

        return extractOpenAiText(response);
    }

    private Optional<String> callOllama(String systemPrompt, String userPrompt) {
        String baseUrl = aiProperties.getBaseUrl() != null && !aiProperties.getBaseUrl().isBlank()
            ? aiProperties.getBaseUrl() : "http://localhost:11434/api/generate";

        String model = aiProperties.getModel() != null && !aiProperties.getModel().isBlank()
            ? aiProperties.getModel() : "llama3.2";

        Map<String, Object> body = Map.of(
            "model", model,
            "system", systemPrompt,
            "prompt", userPrompt,
            "stream", false,
            "format", "json"
        );

        String response = restClient.post()
            .uri(baseUrl)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(String.class);

        return extractOllamaText(response);
    }

    private Optional<String> extractGeminiText(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (!textNode.isMissingNode()) {
                return Optional.of(textNode.asText());
            }
        } catch (Exception e) {
            log.error("Failed to parse Gemini response", e);
        }
        return Optional.empty();
    }

    private Optional<String> extractOpenAiText(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode textNode = root.path("choices").path(0).path("message").path("content");
            if (!textNode.isMissingNode()) {
                return Optional.of(textNode.asText());
            }
        } catch (Exception e) {
            log.error("Failed to parse OpenAI response", e);
        }
        return Optional.empty();
    }

    private Optional<String> extractOllamaText(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode responseNode = root.path("response");
            if (!responseNode.isMissingNode()) {
                return Optional.of(responseNode.asText());
            }
        } catch (Exception e) {
            log.error("Failed to parse Ollama response", e);
        }
        return Optional.empty();
    }
}

