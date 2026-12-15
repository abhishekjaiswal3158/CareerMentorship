package com.ats.resumes.ai;

import com.ats.resumes.dto.CategoryScoreDto;
import com.ats.resumes.service.ResumeScoringService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LlmResumeAssessmentServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ResumeScoringService scoringService = new ResumeScoringService();

    private static class StubLlmClientService extends LlmClientService {
        private final boolean configured;
        private final String provider;
        private final String model;
        private final Optional<String> response;

        StubLlmClientService(ObjectMapper mapper, boolean configured, String provider, String model, Optional<String> response) {
            super(new AiProperties(), mapper);
            this.configured = configured;
            this.provider = provider;
            this.model = model;
            this.response = response;
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public String resolveProvider() {
            return provider;
        }

        @Override
        public String getActiveModel() {
            return model;
        }

        @Override
        public LlmCallOutcome generateDetailed(String systemPrompt, String userPrompt) {
            return response
                .map(text -> new LlmCallOutcome(Optional.of(new LlmResult(text, provider, model)), null))
                .orElseGet(() -> new LlmCallOutcome(Optional.empty(), "Stub error"));
        }
    }

    @Test
    void enhanceAssessment_usesLlmDataDirectlyWhenPresent() {
        String llmJson = """
            {
              "executiveSummary": "Strong Java and Spring Boot engineer with clear backend depth, needing quantified latency metrics.",
              "roleFitSummary": "Well-aligned with Full Stack Developer core backend expectations; frontend frameworks can be highlighted more.",
              "categoryEvaluations": {
                "structure": { "score": 18, "feedback": "Clean layout with standard ATS sections." },
                "skills": { "score": 21, "feedback": "Strong Java/Spring ecosystem coverage." },
                "experience": { "score": 15, "feedback": "Good ownership, add measurable latency/throughput percentages." },
                "projects": { "score": 13, "feedback": "Solid GitHub portfolio project included." },
                "alignment": { "score": 13, "feedback": "Matches core target role stack well." },
                "completeness": { "score": 5, "feedback": "All contact links present." }
              },
              "strengths": ["Strong Spring Boot microservice experience", "Verifiable GitHub portfolio"],
              "gaps": ["Missing frontend TypeScript/Angular examples", "Needs quantified impact metrics"],
              "prioritizedSuggestions": ["Add [X%] latency metrics to backend bullets", "Highlight frontend contributions"],
              "additionalMatchedKeywords": ["Spring Data JPA"],
              "missingKeywords": ["Kubernetes", "Redis"],
              "estimatedYearsExperience": 3,
              "recommendedProgramCategory": "JOB_SWITCH",
              "bulletRewrites": [
                {
                  "original": "Responsible for writing Java backend code.",
                  "improved": "Engineered Spring Boot REST APIs serving [N] requests/day, cutting response latency by [X%].",
                  "explanation": "Replaces passive phrasing with active engineering impact and metric placeholders."
                }
              ]
            }
            """;

        LlmClientService stubClient = new StubLlmClientService(
            objectMapper, true, "GEMINI", "gemini-3.8-flash", Optional.of(llmJson));
        LlmResumeAssessmentService service = new LlmResumeAssessmentService(stubClient, objectMapper);

        String sampleResume = """
            Rahul Sharma
            rahul@example.com | +91 9876543210 | github.com/rahul | linkedin.com/in/rahul
            EXPERIENCE
            Software Engineer at Acme (3 years of experience)
            - Responsible for writing Java backend code and REST APIs using Spring Boot and PostgreSQL.
            PROJECTS
            Store App - github.com/rahul/store
            SKILLS
            Java, Spring Boot, PostgreSQL, Docker, Git
            EDUCATION
            B.Tech Computer Science
            """;

        ResumeScoringService.ScoringResult tier1 = scoringService.evaluate(sampleResume, "Full Stack Developer", null);
        Optional<ResumeScoringService.ScoringResult> enhancedOpt = service.enhanceAssessment(
            sampleResume, "Full Stack Developer", null, tier1);

        assertTrue(enhancedOpt.isPresent());
        ResumeScoringService.ScoringResult enhanced = enhancedOpt.get();

        assertTrue(enhanced.feedback().isAiPowered());
        assertEquals("GEMINI", enhanced.feedback().getAiProvider());
        assertEquals("gemini-3.8-flash", enhanced.feedback().getAiModel());
        assertEquals("JOB_SWITCH", enhanced.recommendedProgramCategory());
        assertEquals(3, enhanced.feedback().getEstimatedYearsExperience());
        assertEquals(1, enhanced.feedback().getBulletRewrites().size());
        assertTrue(enhanced.feedback().getMatchedKeywords().contains("Spring Data JPA"));

        int categorySum = enhanced.categoryScores().stream().mapToInt(CategoryScoreDto::getScore).sum();
        assertEquals(categorySum, enhanced.overallScore());
        assertEquals(85, enhanced.overallScore());
        assertEquals(18, enhanced.structureScore());
        assertEquals(21, enhanced.skillsScore());
        assertEquals(15, enhanced.experienceScore());
        assertEquals(13, enhanced.projectsScore());
        assertEquals(13, enhanced.alignmentScore());
        assertEquals(5, enhanced.completenessScore());
    }

    @Test
    void enhanceAssessment_returnsEmptyOnMalformedJson() {
        LlmClientService stubClient = new StubLlmClientService(
            objectMapper, true, "GEMINI", "gemini-3.8-flash", Optional.of("not-valid-json"));
        LlmResumeAssessmentService service = new LlmResumeAssessmentService(stubClient, objectMapper);

        ResumeScoringService.ScoringResult tier1 = scoringService.evaluate(
            "Experience Skills Education test@example.com", "Full Stack Developer", null);

        LlmResumeAssessmentService.AssessmentOutcome outcome = service.enhanceAssessmentWithOutcome(
            "Experience Skills Education test@example.com", "Full Stack Developer", null, tier1);

        assertTrue(outcome.result().isEmpty());
        assertNotNull(outcome.aiNotice());
    }

    @Test
    void resolveProvider_handlesMissingKeyAndAutoDetection() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("GEMINI");
        props.setApiKey("");
        LlmClientService clientNoKey = new LlmClientService(props, objectMapper);
        assertEquals("DISABLED", clientNoKey.resolveProvider());
        assertFalse(clientNoKey.isConfigured());

        props.setProvider("AUTO");
        props.setApiKey("AIzaSyDummyKeyForTest12345");
        LlmClientService clientGemini = new LlmClientService(props, objectMapper);
        assertEquals("GEMINI", clientGemini.resolveProvider());
        assertTrue(clientGemini.isConfigured());

        props.setApiKey("AQ.DummyAuthKeyForTest12345");
        LlmClientService clientGeminiAq = new LlmClientService(props, objectMapper);
        assertEquals("GEMINI", clientGeminiAq.resolveProvider());
        assertTrue(clientGeminiAq.isConfigured());
    }

    @Test
    void extractGeminiText_skipsThoughtPartsAndExtractsJson() {
        LlmClientService client = new LlmClientService(new AiProperties(), objectMapper);
        String geminiPayload = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "thought": true, "text": "Internal reasoning trace..." },
                      { "text": "{\\"executiveSummary\\": \\"Great profile\\"}" }
                    ]
                  }
                }
              ]
            }
            """;

        Optional<String> extracted = client.extractGeminiText(geminiPayload);
        assertTrue(extracted.isPresent());
        assertEquals("{\"executiveSummary\": \"Great profile\"}", extracted.get());
    }

    @Test
    void generateDetailed_retriesTransient503AndSucceedsOnSecondAttempt() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("GEMINI");
        props.setApiKey("AIzaSyDummyKeyForTest12345");
        props.setModel("gemini-3.8-flash");
        props.setFallbackModels(List.of("gemini-3.8-flash-lite"));
        props.setMaxRetries(2);
        props.setRetryDelayMs(10);

        AtomicInteger attempts = new AtomicInteger(0);
        LlmClientService client = new LlmClientService(props, objectMapper) {
            @Override
            protected String postGeminiRequest(String uri, String apiKey, Map<String, Object> body) {
                int current = attempts.incrementAndGet();
                if (current == 1) {
                    throw HttpServerErrorException.create(
                        HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", null,
                        "{\"error\":{\"code\":503}}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
                }
                return """
                    {
                      "candidates": [
                        { "content": { "parts": [ { "text": "{\\"ok\\":true}" } ] } }
                      ]
                    }
                    """;
            }

            @Override
            protected void sleepBeforeRetry(int attempt) {
                // no-op for fast unit test
            }
        };

        LlmClientService.LlmCallOutcome outcome = client.generateDetailed("sys", "user");
        assertTrue(outcome.result().isPresent());
        assertEquals("GEMINI", outcome.result().get().provider());
        assertEquals("gemini-3.8-flash", outcome.result().get().model());
        assertEquals("{\"ok\":true}", outcome.result().get().content());
        assertEquals(2, attempts.get());
    }

    @Test
    void generateDetailed_returnsClear503NoticeWhenAllRetriesAndFallbacksFail() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("GEMINI");
        props.setApiKey("AIzaSyDummyKeyForTest12345");
        props.setModel("gemini-3.8-flash");
        props.setFallbackModels(List.of("gemini-3.8-flash-lite"));
        props.setMaxRetries(1);
        props.setRetryDelayMs(10);

        AtomicInteger attempts = new AtomicInteger(0);
        LlmClientService client = new LlmClientService(props, objectMapper) {
            @Override
            protected String fetchGeminiModelsJson(String apiKey) {
                return "{\"models\":[]}";
            }

            @Override
            protected String postGeminiRequest(String uri, String apiKey, Map<String, Object> body) {
                attempts.incrementAndGet();
                throw HttpServerErrorException.create(
                    HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", null,
                    "{\"error\":{\"code\":503}}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
            }

            @Override
            protected void sleepBeforeRetry(int attempt) {
                // no-op
            }
        };

        LlmClientService.LlmCallOutcome outcome = client.generateDetailed("sys", "user");
        assertTrue(outcome.result().isEmpty());
        assertNotNull(outcome.failureReason());
        assertTrue(outcome.failureReason().contains("503"));
        assertEquals(3, attempts.get()); // 2 attempts on primary + 1 on fallback
    }

    @Test
    void generateDetailed_discoversLiveFallbackModelWhenPrimary503() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("GEMINI");
        props.setApiKey("AIzaSyDummyKeyForTest12345");
        props.setModel("gemini-3.8-flash");
        props.setFallbackModels(List.of());
        props.setMaxRetries(0);
        props.setRetryDelayMs(10);

        LlmClientService client = new LlmClientService(props, objectMapper) {
            @Override
            protected String fetchGeminiModelsJson(String apiKey) {
                return """
                    {
                      "models": [
                        {
                          "name": "models/gemini-embedding-001",
                          "supportedGenerationMethods": ["embedContent"]
                        },
                        {
                          "name": "models/gemini-3.8-pro",
                          "supportedGenerationMethods": ["generateContent"]
                        },
                        {
                          "name": "models/gemini-3.0-flash",
                          "supportedGenerationMethods": ["generateContent"]
                        }
                      ]
                    }
                    """;
            }

            @Override
            protected String postGeminiRequest(String uri, String apiKey, Map<String, Object> body) {
                if (uri.contains("gemini-3.8-flash")) {
                    throw HttpServerErrorException.create(
                        HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", null,
                        "{\"error\":{\"code\":503}}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
                }
                if (uri.contains("gemini-3.0-flash")) {
                    return """
                        {
                          "candidates": [
                            { "content": { "parts": [ { "text": "{\\"ok\\":\\"from-fallback\\"}" } ] } }
                          ]
                        }
                        """;
                }
                throw new AssertionError("Unexpected URI: " + uri);
            }

            @Override
            protected void sleepBeforeRetry(int attempt) {
                // no-op
            }
        };

        LlmClientService.LlmCallOutcome outcome = client.generateDetailed("sys", "user");
        assertTrue(outcome.result().isPresent());
        assertEquals("gemini-3.0-flash", outcome.result().get().model());
        assertEquals("{\"ok\":\"from-fallback\"}", outcome.result().get().content());
    }

    @Test
    void generateDetailed_usesLocalOllamaAndStripsThinkingBlocks() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("OLLAMA");
        props.setOllamaModel("llama3.1");
        props.setOllamaBaseUrl("http://localhost:11434");
        props.setLogPrompts(true);

        LlmClientService client = new LlmClientService(props, objectMapper) {
            @Override
            protected String fetchOllamaTagsJson(String tagsUrl) {
                return """
                    {
                      "models": [
                        { "name": "nomic-embed-text:latest" },
                        { "name": "llama3.1:latest" }
                      ]
                    }
                    """;
            }

            @Override
            protected String postOllamaGenerate(String generateUrl, Map<String, Object> body) {
                assertEquals("llama3.1:latest", body.get("model"));
                assertEquals("http://localhost:11434/api/generate", generateUrl);
                return """
                    {
                      "response": "<think>Analyzing resume...</think>\\n{\\"executiveSummary\\":\\"Strong Java developer\\"}"
                    }
                    """;
            }
        };

        assertEquals("llama3.1", client.getActiveModel());
        LlmClientService.LlmCallOutcome outcome = client.generateDetailed("sys", "user");
        assertTrue(outcome.result().isPresent());
        assertEquals("OLLAMA", outcome.result().get().provider());
        assertEquals("llama3.1:latest", outcome.result().get().model());
        assertEquals("{\"executiveSummary\":\"Strong Java developer\"}", outcome.result().get().content());
    }

    @Test
    void generateDetailed_returnsClearMessageWhenOllamaServerNotRunning() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("OLLAMA");
        props.setOllamaModel("llama3.1:latest");
        props.setOllamaBaseUrl("http://localhost:11434");

        LlmClientService client = new LlmClientService(props, objectMapper) {
            @Override
            protected String fetchOllamaTagsJson(String tagsUrl) {
                throw new ResourceAccessException("Connection refused");
            }
        };

        LlmClientService.LlmCallOutcome outcome = client.generateDetailed("sys", "user");
        assertTrue(outcome.result().isEmpty());
        assertNotNull(outcome.failureReason());
        assertTrue(outcome.failureReason().contains("Local Ollama server is not running"));
    }

    @Test
    void resolveProvider_supportsMistralAndIsolatesGeminiConfig() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("MISTRAL");
        props.setApiKey("AIzaSyGeminiKeyShouldNotBeUsedForMistral");
        props.setModel("gemini-3.8-flash");
        props.setMistralApiKey("");
        props.setMistralModel("mistral-small-latest");

        LlmClientService missingMistralKeyClient = new LlmClientService(props, objectMapper);
        assertEquals("DISABLED", missingMistralKeyClient.resolveProvider());
        assertFalse(missingMistralKeyClient.isConfigured());

        props.setMistralApiKey("mistral-secret-test-key");
        LlmClientService mistralClient = new LlmClientService(props, objectMapper);
        assertEquals("MISTRAL", mistralClient.resolveProvider());
        assertEquals("mistral-small-latest", mistralClient.getActiveModel());
        assertTrue(mistralClient.isConfigured());

        props.setProvider("AUTO");
        props.setApiKey("");
        LlmClientService autoMistralClient = new LlmClientService(props, objectMapper);
        assertEquals("MISTRAL", autoMistralClient.resolveProvider());
    }

    @Test
    void generateDetailed_usesMistralAndRetriesTransient429() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("MISTRAL");
        props.setMistralApiKey("mistral-secret-test-key");
        props.setMistralModel("mistral-small-latest");
        props.setModel("gemini-3.8-flash");
        props.setMaxRetries(1);
        props.setRetryDelayMs(10);

        AtomicInteger attempts = new AtomicInteger(0);
        LlmClientService client = new LlmClientService(props, objectMapper) {
            @Override
            protected String postChatCompletionsRequest(String uri, String apiKey, Map<String, Object> body) {
                assertEquals("https://api.mistral.ai/v1/chat/completions", uri);
                assertEquals("mistral-secret-test-key", apiKey);
                assertEquals("mistral-small-latest", body.get("model"));
                assertEquals(Map.of("type", "json_object"), body.get("response_format"));

                if (attempts.incrementAndGet() == 1) {
                    HttpHeaders headers = new HttpHeaders();
                    headers.add("Retry-After", "0.01");
                    headers.add("x-ratelimit-remaining-req-minute", "0");
                    throw HttpClientErrorException.create(
                        HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", headers,
                        "{\"message\":\"rate limited\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
                }
                return """
                    {
                      "choices": [
                        {
                          "message": {
                            "content": "{\\"executiveSummary\\":\\"Strong systems engineer\\"}"
                          }
                        }
                      ]
                    }
                    """;
            }

            @Override
            protected void sleepBeforeRetry(int attempt) {
                // no-op for fast unit test
            }
        };

        LlmClientService.LlmCallOutcome outcome = client.generateDetailed("sys", "user");
        assertTrue(outcome.result().isPresent());
        assertEquals("MISTRAL", outcome.result().get().provider());
        assertEquals("mistral-small-latest", outcome.result().get().model());
        assertEquals("{\"executiveSummary\":\"Strong systems engineer\"}", outcome.result().get().content());
        assertEquals(2, attempts.get());
    }

    @Test
    void generateDetailed_failsFastOnMistral402PaymentRequired() {
        AiProperties props = new AiProperties();
        props.setEnabled(true);
        props.setProvider("MISTRAL");
        props.setMistralApiKey("mistral-secret-test-key");
        props.setMistralModel("mistral-small-latest");
        props.setMaxRetries(2);
        props.setRetryDelayMs(10);

        AtomicInteger attempts = new AtomicInteger(0);
        LlmClientService client = new LlmClientService(props, objectMapper) {
            @Override
            protected String postChatCompletionsRequest(String uri, String apiKey, Map<String, Object> body) {
                attempts.incrementAndGet();
                throw HttpClientErrorException.create(
                    HttpStatus.PAYMENT_REQUIRED, "Payment Required", null,
                    "{\"message\":\"Payment required\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
            }
        };

        LlmClientService.LlmCallOutcome outcome = client.generateDetailed("sys", "user");
        assertTrue(outcome.result().isEmpty());
        assertNotNull(outcome.failureReason());
        assertTrue(outcome.failureReason().contains("402"));
        assertTrue(outcome.failureReason().contains("billing / API plan required"));
        assertEquals(1, attempts.get());
    }
}
