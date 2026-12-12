package com.ats.resumes.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

@Service
@Slf4j
public class LlmClientService {

    public record LlmResult(String content, String provider, String model) {}
    public record LlmCallOutcome(Optional<LlmResult> result, String failureReason) {}
    private record CachedModels(List<String> models, long expiresAtMs) {}

    private static final int MAX_FALLBACK_MODELS_TO_TRY = 3;
    private static final long MODEL_CACHE_TTL_MS = 10 * 60 * 1000L;

    private final AiProperties aiProperties;
    private final RestClient restClient;
    private final RestClient ollamaRestClient;
    private final ObjectMapper objectMapper;
    private final AtomicReference<CachedModels> discoveredModelCache = new AtomicReference<>();

    public LlmClientService(AiProperties aiProperties, ObjectMapper objectMapper) {
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(5000));
        factory.setReadTimeout(Duration.ofMillis(Math.max(5000, aiProperties.getTimeoutMs())));

        this.restClient = RestClient.builder()
            .requestFactory(factory)
            .build();

        SimpleClientHttpRequestFactory ollamaFactory = new SimpleClientHttpRequestFactory();
        ollamaFactory.setConnectTimeout(Duration.ofMillis(5000));
        ollamaFactory.setReadTimeout(Duration.ofMillis(Math.max(10000, aiProperties.getOllamaTimeoutMs())));

        this.ollamaRestClient = RestClient.builder()
            .requestFactory(ollamaFactory)
            .build();
    }

    public Optional<String> generate(String systemPrompt, String userPrompt) {
        return generateDetailed(systemPrompt, userPrompt)
            .result()
            .map(LlmResult::content);
    }

    public LlmCallOutcome generateDetailed(String systemPrompt, String userPrompt) {
        if (!aiProperties.isEnabled()) {
            return new LlmCallOutcome(Optional.empty(), "AI enhancement is disabled.");
        }

        String provider = resolveProvider();
        if ("DISABLED".equalsIgnoreCase(provider)) {
            return new LlmCallOutcome(Optional.empty(),
                "No LLM API key configured. Set GEMINI_API_KEY to enable Live Gemini AI.");
        }

        if (aiProperties.isLogPrompts()) {
            log.info("\n================ LLM INPUT ({} / {}) ================\n[SYSTEM PROMPT]\n{}\n\n[USER PROMPT]\n{}\n====================================================",
                provider, getActiveModel(), systemPrompt, userPrompt);
        }

        long startMs = System.currentTimeMillis();
        LlmCallOutcome outcome;
        try {
            outcome = switch (provider.toUpperCase(Locale.ROOT)) {
                case "GEMINI" -> callGeminiWithRetry(systemPrompt, userPrompt);
                case "OPENAI" -> callOpenAi(systemPrompt, userPrompt);
                case "MISTRAL" -> callMistral(systemPrompt, userPrompt);
                case "OLLAMA" -> callOllama(systemPrompt, userPrompt);
                default -> new LlmCallOutcome(Optional.empty(), "Unsupported AI provider: " + provider);
            };
        } catch (Exception e) {
            log.warn("LLM Tier 2 call failed with provider {}. Falling back to Tier 1 heuristics. Reason: {}",
                provider, e.getMessage());
            outcome = new LlmCallOutcome(Optional.empty(),
                "Live " + provider + " AI temporarily failed. Showing deterministic ATS analysis.");
        }

        long elapsedMs = System.currentTimeMillis() - startMs;
        if (aiProperties.isLogPrompts()) {
            if (outcome.result().isPresent()) {
                LlmResult res = outcome.result().get();
                log.info("\n================ LLM OUTPUT ({} / {} in {} ms) ================\n{}\n==============================================================",
                    res.provider(), res.model(), elapsedMs, res.content());
            } else {
                log.warn("\n================ LLM OUTPUT FAILED ({} in {} ms) ================\nReason: {}\n===============================================================",
                    provider, elapsedMs, outcome.failureReason());
            }
        }

        return outcome;
    }

    public boolean isConfigured() {
        return aiProperties.isEnabled() && !"DISABLED".equalsIgnoreCase(resolveProvider());
    }

    public String getActiveModel() {
        String provider = resolveProvider();
        if ("DISABLED".equalsIgnoreCase(provider)) {
            return "heuristic-v1";
        }
        if ("OLLAMA".equalsIgnoreCase(provider)) {
            if (aiProperties.getOllamaModel() != null && !aiProperties.getOllamaModel().isBlank()) {
                return aiProperties.getOllamaModel().trim();
            }
            String configured = aiProperties.getModel();
            if (configured != null && !configured.isBlank()
                && !configured.startsWith("gemini-") && !configured.startsWith("gpt-")) {
                return configured.trim();
            }
            return "llama3.1:latest";
        }
        if (aiProperties.getModel() != null && !aiProperties.getModel().isBlank()) {
            return aiProperties.getModel().trim();
        }
        return switch (provider.toUpperCase(Locale.ROOT)) {
            case "GEMINI" -> "gemini-3.8-flash";
            case "OPENAI" -> "gpt-4o-mini";
            default -> "gemini-3.8-flash";
        };
    }

    public String resolveProvider() {
        if (!aiProperties.isEnabled()) {
            return "DISABLED";
        }

        String configured = aiProperties.getProvider() != null ? aiProperties.getProvider().trim() : "AUTO";
        boolean hasKey = aiProperties.getApiKey() != null && !aiProperties.getApiKey().isBlank();

        if ("AUTO".equalsIgnoreCase(configured)) {
            if (hasKey) {
                String trimmedKey = aiProperties.getApiKey().trim();
                if (trimmedKey.startsWith("AIza") || trimmedKey.startsWith("AQ.")) {
                    return "GEMINI";
                }
                if (trimmedKey.startsWith("mstrl_") || trimmedKey.startsWith("mst")) {
                    return "MISTRAL";
                }
                return "OPENAI";
            }
            return "DISABLED";
        }

        if (("GEMINI".equalsIgnoreCase(configured) || "OPENAI".equalsIgnoreCase(configured)) && !hasKey) {
            return "DISABLED";
        }

        return configured.toUpperCase(Locale.ROOT);
    }

    private LlmCallOutcome callGeminiWithRetry(String systemPrompt, String userPrompt) {
        String apiKey = aiProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return new LlmCallOutcome(Optional.empty(), "GEMINI_API_KEY is missing.");
        }

        String primaryModel = getActiveModel();
        int maxRetries = Math.max(0, aiProperties.getMaxRetries());

        Map<String, Object> body = Map.of(
            "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
            "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt)))),
            "generationConfig", Map.of(
                "temperature", 0.2,
                "maxOutputTokens", aiProperties.getMaxOutputTokens(),
                "responseMimeType", "application/json"
            )
        );

        // 1. Try primary configured model with retries for transient spikes (503/429/timeout)
        ModelAttemptOutcome primaryAttempt = tryGeminiModel(
            primaryModel,
            (aiProperties.getBaseUrl() != null && !aiProperties.getBaseUrl().isBlank())
                ? aiProperties.getBaseUrl()
                : buildGeminiGenerateUri(primaryModel),
            apiKey,
            body,
            1 + maxRetries
        );
        if (primaryAttempt.result().isPresent()) {
            return new LlmCallOutcome(primaryAttempt.result(), null);
        }
        if (primaryAttempt.authFailure()) {
            return new LlmCallOutcome(Optional.empty(), primaryAttempt.failureReason());
        }

        String primaryFailure = primaryAttempt.failureReason();

        // 2. Dynamically discover other enabled Gemini generateContent models + configured fallbacks
        List<String> fallbackCandidates = buildGeminiFallbackModels(apiKey, primaryModel);
        int triedFallbacks = 0;
        for (String fallbackModel : fallbackCandidates) {
            if (triedFallbacks >= MAX_FALLBACK_MODELS_TO_TRY) {
                break;
            }
            triedFallbacks++;
            log.info("Primary Gemini model '{}' unavailable; trying fallback model '{}'", primaryModel, fallbackModel);

            ModelAttemptOutcome fallbackAttempt = tryGeminiModel(
                fallbackModel,
                buildGeminiGenerateUri(fallbackModel),
                apiKey,
                body,
                1
            );
            if (fallbackAttempt.result().isPresent()) {
                return new LlmCallOutcome(fallbackAttempt.result(), null);
            }
            if (fallbackAttempt.authFailure()) {
                return new LlmCallOutcome(Optional.empty(), fallbackAttempt.failureReason());
            }
        }

        return new LlmCallOutcome(Optional.empty(), primaryFailure);
    }

    private record ModelAttemptOutcome(Optional<LlmResult> result, String failureReason, boolean authFailure) {}

    private ModelAttemptOutcome tryGeminiModel(
            String model,
            String uri,
            String apiKey,
            Map<String, Object> body,
            int maxAttempts) {

        String lastFailure = "Gemini service temporarily unavailable for model " + model + ".";

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String response = postGeminiRequest(uri, apiKey, body);
                Optional<String> extracted = extractGeminiText(response)
                    .map(LlmClientService::stripMarkdownCodeFences);

                if (extracted.isPresent() && !extracted.get().isBlank()) {
                    return new ModelAttemptOutcome(Optional.of(new LlmResult(extracted.get(), "GEMINI", model)), null, false);
                }
                lastFailure = "Gemini returned an empty response for model " + model + ".";
                break;
            } catch (HttpStatusCodeException ex) {
                int code = ex.getStatusCode().value();
                lastFailure = summarizeGeminiHttpError(code, model);
                log.warn("Gemini call failed (model={}, attempt={}/{}, status={}): {}",
                    model, attempt, maxAttempts, code, ex.getResponseBodyAsString());

                if (code == 401 || code == 403) {
                    return new ModelAttemptOutcome(Optional.empty(), lastFailure, true);
                }
                if (code == 404 || code == 400) {
                    break;
                }
                if (isTransientStatus(code) && attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                }
            } catch (ResourceAccessException ex) {
                lastFailure = "Gemini API request timed out for model " + model + ".";
                log.warn("Gemini call timed out (model={}, attempt={}/{}): {}",
                    model, attempt, maxAttempts, ex.getMessage());
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                }
            } catch (Exception ex) {
                lastFailure = "Unexpected Gemini error (" + ex.getClass().getSimpleName() + ").";
                log.warn("Gemini call failed unexpectedly (model={}): {}", model, ex.getMessage());
                break;
            }
        }

        return new ModelAttemptOutcome(Optional.empty(), lastFailure, false);
    }

    private String buildGeminiGenerateUri(String model) {
        return "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
    }

    private List<String> buildGeminiFallbackModels(String apiKey, String primaryModel) {
        Set<String> candidates = new LinkedHashSet<>();

        // Configured fallbacks first (if any)
        if (aiProperties.getFallbackModels() != null) {
            for (String fallback : aiProperties.getFallbackModels()) {
                if (fallback != null && !fallback.isBlank() && !fallback.trim().equalsIgnoreCase(primaryModel)) {
                    candidates.add(fallback.trim());
                }
            }
        }

        // Live discovered models via Google ModelService.ListModels
        for (String discovered : discoverGeminiGenerateContentModels(apiKey)) {
            if (!discovered.equalsIgnoreCase(primaryModel)) {
                candidates.add(discovered);
            }
        }

        return new ArrayList<>(candidates);
    }

    List<String> discoverGeminiGenerateContentModels(String apiKey) {
        CachedModels cached = discoveredModelCache.get();
        long now = System.currentTimeMillis();
        if (cached != null && now < cached.expiresAtMs()) {
            return cached.models();
        }

        try {
            String json = fetchGeminiModelsJson(apiKey);
            if (json == null || json.isBlank()) {
                return List.of();
            }

            JsonNode root = objectMapper.readTree(json);
            JsonNode modelsNode = root.path("models");
            if (!modelsNode.isArray()) {
                return List.of();
            }

            List<String> flashModels = new ArrayList<>();
            List<String> otherModels = new ArrayList<>();

            for (JsonNode modelNode : modelsNode) {
                String fullName = modelNode.path("name").asText("");
                if (!fullName.startsWith("models/gemini")) {
                    continue;
                }
                String modelId = fullName.substring("models/".length());
                String lowerId = modelId.toLowerCase(Locale.ROOT);

                // Skip non-text / specialized media or embedding models
                if (lowerId.contains("embedding") || lowerId.contains("imagen") || lowerId.contains("veo")
                    || lowerId.contains("tts") || lowerId.contains("audio") || lowerId.contains("live")
                    || lowerId.contains("robotics") || lowerId.contains("computer-use")
                    || lowerId.contains("aqa") || lowerId.contains("bisect") || lowerId.contains("image")) {
                    continue;
                }

                boolean supportsGenerateContent = false;
                for (JsonNode method : modelNode.path("supportedGenerationMethods")) {
                    if ("generateContent".equals(method.asText(""))) {
                        supportsGenerateContent = true;
                        break;
                    }
                }
                if (!supportsGenerateContent) {
                    continue;
                }

                if (lowerId.contains("flash")) {
                    flashModels.add(modelId);
                } else {
                    otherModels.add(modelId);
                }
            }

            // Prefer newer Flash models first, then other text Gemini models
            flashModels.sort(Comparator.reverseOrder());
            otherModels.sort(Comparator.reverseOrder());

            List<String> ordered = new ArrayList<>(flashModels);
            ordered.addAll(otherModels);

            if (!ordered.isEmpty()) {
                log.info("Discovered {} available Gemini generateContent models via ListModels: {}", ordered.size(), ordered);
                discoveredModelCache.set(new CachedModels(Collections.unmodifiableList(ordered), now + MODEL_CACHE_TTL_MS));
            }
            return ordered;
        } catch (Exception e) {
            log.warn("Failed to list Gemini models dynamically: {}", e.getMessage());
            return List.of();
        }
    }

    protected String fetchGeminiModelsJson(String apiKey) {
        return restClient.get()
            .uri("https://generativelanguage.googleapis.com/v1beta/models?pageSize=50")
            .header("x-goog-api-key", apiKey)
            .retrieve()
            .body(String.class);
    }

    protected String postGeminiRequest(String uri, String apiKey, Map<String, Object> body) {
        return restClient.post()
            .uri(uri)
            .header("x-goog-api-key", apiKey)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(String.class);
    }

    protected void sleepBeforeRetry(int attempt) {
        long delayMs = Math.max(100L, aiProperties.getRetryDelayMs()) * attempt;
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean isTransientStatus(int statusCode) {
        return statusCode == 429 || statusCode == 500 || statusCode == 502 || statusCode == 503 || statusCode == 504;
    }

    private String summarizeGeminiHttpError(int statusCode, String model) {
        return switch (statusCode) {
            case 503 -> "Google Gemini (" + model + ") is experiencing temporary high demand (503). Showing deterministic ATS rubric results — please retry in a moment.";
            case 429 -> "Google Gemini rate limit / quota reached (429) for " + model + ". Showing deterministic ATS rubric results.";
            case 401, 403 -> "Google Gemini API key was rejected (" + statusCode + "). Check GEMINI_API_KEY in backend/.env.";
            case 404 -> "Configured Gemini model (" + model + ") is unavailable (404). Update GEMINI_MODEL in backend/.env.";
            default -> "Google Gemini returned HTTP " + statusCode + ". Showing deterministic ATS rubric results.";
        };
    }

    private LlmCallOutcome callOpenAi(String systemPrompt, String userPrompt) {
        String apiKey = aiProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return new LlmCallOutcome(Optional.empty(), "OPENAI API key is missing.");
        }

        String baseUrl = aiProperties.getBaseUrl() != null && !aiProperties.getBaseUrl().isBlank()
            ? aiProperties.getBaseUrl() : "https://api.openai.com/v1/chat/completions";

        String model = getActiveModel();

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

        Optional<String> extracted = extractOpenAiText(response).map(LlmClientService::stripMarkdownCodeFences);
        if (extracted.isPresent() && !extracted.get().isBlank()) {
            return new LlmCallOutcome(
                Optional.of(new LlmResult(extracted.get(), "OPENAI", model)), null);
        }
        return new LlmCallOutcome(Optional.empty(), "OpenAI returned an empty response.");
    }

    private LlmCallOutcome callMistral(String systemPrompt, String userPrompt) {
        String apiKey = aiProperties.getApiKey();

        if (apiKey == null || apiKey.isBlank()) {
            return new LlmCallOutcome(Optional.empty(), "MISTRAL API key is missing.");
        }

        String baseUrl = aiProperties.getBaseUrl() != null && !aiProperties.getBaseUrl().isBlank()
                ? aiProperties.getBaseUrl()
                : "https://api.mistral.ai/v1/chat/completions";

        String model = aiProperties.getModel() != null && !aiProperties.getModel().isBlank()
                ? aiProperties.getModel()
                : "ministral-8b-latest";

        int maxRetries = aiProperties.getMaxRetries();
        long retryDelayMs = aiProperties.getRetryDelayMs();

        List<Map<String, String>> messages = List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        );

        Map<String, Object> body = Map.of(
                "model", model,
                "messages", messages,
                "temperature", 0.7
        );

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                String response = restClient.post()
                        .uri(baseUrl)
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .body(body)
                        .retrieve()
                        .body(String.class);

                Optional<String> extracted = extractOpenAiText(response)
                        .map(LlmClientService::stripMarkdownCodeFences);

                if (extracted.isPresent() && !extracted.get().isBlank()) {
                    return new LlmCallOutcome(
                            Optional.of(new LlmResult(extracted.get(), "MISTRAL", model)),
                            null
                    );
                }

                return new LlmCallOutcome(
                        Optional.empty(),
                        "Mistral returned an empty response."
                );

            } catch (HttpClientErrorException.TooManyRequests ex) {

                if (attempt == maxRetries) {
                    return new LlmCallOutcome(
                            Optional.empty(),
                            "Mistral rate limit exceeded after " + maxRetries + " retries."
                    );
                }

                long waitTime = retryDelayMs * (long) Math.pow(2, attempt);

                // Use Retry-After header if Mistral provides it.
                String retryAfter = ex.getResponseHeaders() != null
                        ? ex.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER)
                        : null;

                if (retryAfter != null) {
                    try {
                        waitTime = Long.parseLong(retryAfter.trim()) * 1000;
                    } catch (NumberFormatException ignored) {
                        // Use exponential backoff if Retry-After is not numeric.
                    }
                }

                log.warn(
                        "Mistral rate limit (429). Retry {}/{} after {} ms",
                        attempt + 1, maxRetries, waitTime
                );

                try {
                    Thread.sleep(waitTime);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();

                    return new LlmCallOutcome(
                            Optional.empty(),
                            "Mistral retry interrupted."
                    );
                }
            }
        }

        return new LlmCallOutcome(Optional.empty(), "Mistral request failed.");
    }

    private LlmCallOutcome callOllama(String systemPrompt, String userPrompt) {
        String rootUrl = resolveOllamaRootUrl();
        String configuredModel = getActiveModel();

        List<String> installedModels;
        try {
            installedModels = listInstalledOllamaModels(rootUrl);
        } catch (ResourceAccessException ex) {
            log.warn("Local Ollama server is not reachable at {}: {}", rootUrl, ex.getMessage());
            return new LlmCallOutcome(Optional.empty(),
                "Local Ollama server is not running on " + rootUrl + ". Start it with 'brew services start ollama' or 'ollama serve'.");
        } catch (Exception ex) {
            log.warn("Failed to query Ollama models at {}: {}", rootUrl, ex.getMessage());
            installedModels = List.of();
        }

        String modelToUse = selectOllamaModel(configuredModel, installedModels);
        if (modelToUse == null) {
            return new LlmCallOutcome(Optional.empty(),
                "Local Ollama is running, but no chat models are installed. Run 'ollama pull llama3.1' or 'ollama pull llama3.2'.");
        }

        String generateUrl = rootUrl + "/api/generate";
        Map<String, Object> body = Map.of(
            "model", modelToUse,
            "system", systemPrompt,
            "prompt", userPrompt,
            "stream", false,
            "format", "json",
            "options", Map.of(
                "temperature", 0.2,
                "num_predict", Math.min(4096, Math.max(1024, aiProperties.getMaxOutputTokens()))
            )
        );

        try {
            log.info("Calling local Ollama model '{}' at {}", modelToUse, generateUrl);
            String response = postOllamaGenerate(generateUrl, body);
            Optional<String> extracted = extractOllamaText(response)
                .map(LlmClientService::stripThinkingBlocks)
                .map(LlmClientService::stripMarkdownCodeFences);

            if (extracted.isPresent() && !extracted.get().isBlank()) {
                return new LlmCallOutcome(Optional.of(new LlmResult(extracted.get(), "OLLAMA", modelToUse)), null);
            }
            return new LlmCallOutcome(Optional.empty(), "Ollama returned an empty response for model " + modelToUse + ".");
        } catch (HttpStatusCodeException ex) {
            log.warn("Ollama call failed (model={}, status={}): {}", modelToUse, ex.getStatusCode().value(), ex.getResponseBodyAsString());
            return new LlmCallOutcome(Optional.empty(),
                "Local Ollama returned HTTP " + ex.getStatusCode().value() + " for model '" + modelToUse + "'.");
        } catch (ResourceAccessException ex) {
            log.warn("Ollama request timed out or connection dropped (model={}): {}", modelToUse, ex.getMessage());
            return new LlmCallOutcome(Optional.empty(),
                "Local Ollama timed out while generating response for '" + modelToUse + "'. Try a smaller model or increase OLLAMA_TIMEOUT_MS.");
        }
    }

    private String resolveOllamaRootUrl() {
        String raw = (aiProperties.getOllamaBaseUrl() != null && !aiProperties.getOllamaBaseUrl().isBlank())
            ? aiProperties.getOllamaBaseUrl().trim()
            : ((aiProperties.getBaseUrl() != null && !aiProperties.getBaseUrl().isBlank())
                ? aiProperties.getBaseUrl().trim()
                : "http://localhost:11434");

        if (raw.endsWith("/api/generate")) {
            raw = raw.substring(0, raw.length() - "/api/generate".length());
        }
        if (raw.endsWith("/")) {
            raw = raw.substring(0, raw.length() - 1);
        }
        return raw;
    }

    private List<String> listInstalledOllamaModels(String rootUrl) throws Exception {
        String json = fetchOllamaTagsJson(rootUrl + "/api/tags");
        if (json == null || json.isBlank()) {
            return List.of();
        }
        JsonNode root = objectMapper.readTree(json);
        JsonNode modelsNode = root.path("models");
        if (!modelsNode.isArray()) {
            return List.of();
        }
        List<String> models = new ArrayList<>();
        for (JsonNode node : modelsNode) {
            String name = node.path("name").asText("").trim();
            String lower = name.toLowerCase(Locale.ROOT);
            if (!name.isBlank() && !lower.contains("embed")) {
                models.add(name);
            }
        }
        return models;
    }

    private String selectOllamaModel(String configuredModel, List<String> installedModels) {
        if (installedModels == null || installedModels.isEmpty()) {
            // If /api/tags failed (empty list from non-connection error), try configuredModel anyway if non-blank
            return null;
        }
        for (String installed : installedModels) {
            if (installed.equalsIgnoreCase(configuredModel)
                || installed.equalsIgnoreCase(configuredModel + ":latest")
                || (!configuredModel.contains(":") && installed.startsWith(configuredModel + ":"))) {
                return installed;
            }
        }
        log.info("Configured Ollama model '{}' not found locally; auto-selecting installed model '{}'",
            configuredModel, installedModels.get(0));
        return installedModels.get(0);
    }

    protected String fetchOllamaTagsJson(String tagsUrl) {
        return ollamaRestClient.get()
            .uri(tagsUrl)
            .retrieve()
            .body(String.class);
    }

    protected String postOllamaGenerate(String generateUrl, Map<String, Object> body) {
        return ollamaRestClient.post()
            .uri(generateUrl)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(String.class);
    }

    public static String stripThinkingBlocks(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("(?s)<think>.*?</think>", "").trim();
    }

    public static String stripMarkdownCodeFences(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7);
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        return cleaned.trim();
    }

    Optional<String> extractGeminiText(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            if (parts.isArray()) {
                for (JsonNode part : parts) {
                    if (!part.path("thought").asBoolean(false)) {
                        JsonNode textNode = part.path("text");
                        if (!textNode.isMissingNode() && !textNode.isNull() && !textNode.asText().isBlank()) {
                            return Optional.of(textNode.asText());
                        }
                    }
                }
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
            if (!textNode.isMissingNode() && !textNode.isNull()) {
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
            if (!responseNode.isMissingNode() && !responseNode.isNull()) {
                return Optional.of(responseNode.asText());
            }
        } catch (Exception e) {
            log.error("Failed to parse Ollama response", e);
        }
        return Optional.empty();
    }
}
