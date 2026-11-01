package com.ats.resumes.ai;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.ai")
@Data
public class AiProperties {
    private boolean enabled = true;
    private String provider = "AUTO"; // GEMINI, OPENAI, OLLAMA, AUTO
    private String apiKey = "";
    private String model = "gemini-1.5-flash";
    private String baseUrl = "";
    private int timeoutMs = 7000;
}

