package com.ats.resumes.ai;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@ConfigurationProperties(prefix = "app.ai")
@Data
public class AiProperties {
    private boolean enabled = true;
    private String provider = "GEMINI"; // GEMINI, MISTRAL, OPENAI, OLLAMA, AUTO
    private String apiKey = "";
    private String model = "gemini-3.8-flash";
    private List<String> fallbackModels = new ArrayList<>();
    private String baseUrl = "";
    private int timeoutMs = 25000;
    private int maxOutputTokens = 4096;
    private int maxRetries = 10;
    private long retryDelayMs = 800;

    // Local Ollama configuration
    private String ollamaModel = "llama3.1:latest";
    private String ollamaBaseUrl = "http://localhost:11434";
    private int ollamaTimeoutMs = 90000;

    // Mistral AI configuration
    private String mistralApiKey = "";
    private String mistralModel = "mistral-small-latest";
    private String mistralBaseUrl = "https://api.mistral.ai/v1/chat/completions";

    // Debug logging for LLM inputs/outputs (keep false in production per privacy policy)
    private boolean logPrompts = false;
}
