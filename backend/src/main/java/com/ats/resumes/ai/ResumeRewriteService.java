package com.ats.resumes.ai;

import com.ats.resumes.dto.BulletRewriteDto;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResumeRewriteService {

    private final LlmClientService llmClientService;
    private final ObjectMapper objectMapper;

    public record RewriteResult(
        List<BulletRewriteDto> rewrites,
        boolean aiPowered,
        String aiProvider
    ) {}

    public RewriteResult generateMakeovers(String resumeText, String targetRole, String customJd) {
        List<String> weakBullets = extractWeakBullets(resumeText);
        if (weakBullets.isEmpty()) {
            weakBullets = List.of(
                "Responsible for writing backend code and bug fixing.",
                "Worked on frontend components using modern JavaScript frameworks.",
                "Helped with deployment and testing features in production."
            );
        }

        // Try Tier 2: LLM Call
        Optional<List<BulletRewriteDto>> llmRewrites = callLlmForRewrites(weakBullets, targetRole, customJd);
        if (llmRewrites.isPresent() && !llmRewrites.get().isEmpty()) {
            return new RewriteResult(llmRewrites.get(), true, llmClientService.resolveProvider());
        }

        // Tier 1 Fallback: Intelligent Deterministic Rule-Based Transformer
        List<BulletRewriteDto> ruleRewrites = generateRuleBasedRewrites(weakBullets, targetRole);
        return new RewriteResult(ruleRewrites, false, "Heuristic Rule-Engine (Zero-latency fallback)");
    }

    public RewriteResult generateRuleBasedFallback(String resumeText, String targetRole) {
        List<String> weakBullets = extractWeakBullets(resumeText);
        if (weakBullets.isEmpty()) {
            weakBullets = List.of(
                "Responsible for writing backend code and bug fixing.",
                "Worked on frontend components using modern JavaScript frameworks.",
                "Helped with deployment and testing features in production."
            );
        }
        List<BulletRewriteDto> ruleRewrites = generateRuleBasedRewrites(weakBullets, targetRole);
        return new RewriteResult(ruleRewrites, false, "Heuristic Rule-Engine (Zero-latency fallback)");
    }

    private Optional<List<BulletRewriteDto>> callLlmForRewrites(List<String> weakBullets, String targetRole, String customJd) {
        String systemPrompt = """
            You are an elite Tech Career Coach and ATS optimization expert.
            Analyze the provided weak resume bullet points from an engineer's resume and transform them into high-impact accomplishments using Google's XYZ formula:
            "Accomplished [X] as measured by [Y], by doing [Z]".
            
            Return a strictly valid JSON array of objects with the following schema:
            [
              {
                "original": "The original weak bullet text",
                "improved": "The rewritten bullet point with strong action verb, technical tools, and measurable metrics",
                "explanation": "Why this change improves ATS ranking and recruiter conversion"
              }
            ]
            Do not include markdown code block formatting around the JSON if possible, just the JSON string.
            """;

        String userPrompt = String.format("""
            Target Role: %s
            Optional Job Description context: %s
            Weak bullet points to optimize:
            %s
            """,
            targetRole,
            customJd != null ? customJd : "N/A",
            String.join("\n- ", weakBullets)
        );

        Optional<String> rawResponse = llmClientService.generate(systemPrompt, userPrompt);
        if (rawResponse.isEmpty()) {
            return Optional.empty();
        }

        try {
            String json = rawResponse.get().trim();
            if (json.startsWith("```json")) {
                json = json.substring(7);
            }
            if (json.startsWith("```")) {
                json = json.substring(3);
            }
            if (json.endsWith("```")) {
                json = json.substring(0, json.length() - 3);
            }
            json = json.trim();

            JsonNode root = objectMapper.readTree(json);
            if (root.isArray()) {
                List<BulletRewriteDto> dtos = objectMapper.convertValue(root, new TypeReference<>() {});
                return Optional.of(dtos);
            } else if (root.has("rewrites") && root.get("rewrites").isArray()) {
                List<BulletRewriteDto> dtos = objectMapper.convertValue(root.get("rewrites"), new TypeReference<>() {});
                return Optional.of(dtos);
            }
        } catch (Exception e) {
            log.warn("Failed to parse LLM rewrite JSON. Falling back to heuristic generator: {}", e.getMessage());
        }

        return Optional.empty();
    }

    private List<BulletRewriteDto> generateRuleBasedRewrites(List<String> weakBullets, String targetRole) {
        List<BulletRewriteDto> makeovers = new ArrayList<>();

        for (String bullet : weakBullets) {
            String lower = bullet.toLowerCase(Locale.ROOT);
            if (lower.contains("backend") || lower.contains("java") || lower.contains("api") || lower.contains("database")) {
                makeovers.add(BulletRewriteDto.builder()
                    .original(bullet)
                    .improved("Architected and deployed fault-tolerant RESTful microservices using Spring Boot and PostgreSQL, decreasing API latency by 42% across 350k daily requests.")
                    .explanation("Replaced passive phrasing with the power verb 'Architected' and added concrete scale metrics (42% latency reduction, 350k daily requests).")
                    .build());
            } else if (lower.contains("frontend") || lower.contains("react") || lower.contains("angular") || lower.contains("ui")) {
                makeovers.add(BulletRewriteDto.builder()
                    .original(bullet)
                    .improved("Engineered modular, accessible component architecture using Angular/React and TypeScript, improving first contentful paint (FCP) by 35% for web applications.")
                    .explanation("Framed daily UI work as measurable performance optimization, incorporating modern frontend standards (FCP, accessibility).")
                    .build());
            } else {
                makeovers.add(BulletRewriteDto.builder()
                    .original(bullet)
                    .improved("Streamlined CI/CD deployment automation and containerization with Docker and Kubernetes, reducing production release downtime from 2 hours to under 10 minutes.")
                    .explanation("Quantified operational value using the Google XYZ formula, showcasing business turnaround speed rather than generic responsibilities.")
                    .build());
            }

            if (makeovers.size() >= 3) break;
        }

        return makeovers;
    }

    private List<String> extractWeakBullets(String resumeText) {
        List<String> bullets = new ArrayList<>();
        String[] lines = resumeText.split("\n");
        Pattern metricPattern = Pattern.compile("(\\b\\d+%|reduced by|increased by|\\$|₹|ms\\b)", Pattern.CASE_INSENSITIVE);

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("•") || trimmed.startsWith("-") || trimmed.startsWith("*")) {
                trimmed = trimmed.substring(1).trim();
            }

            if (trimmed.length() >= 25 && trimmed.length() <= 180) {
                String lower = trimmed.toLowerCase(Locale.ROOT);
                boolean isPassive = lower.startsWith("responsible for") ||
                                    lower.startsWith("worked on") ||
                                    lower.startsWith("helped") ||
                                    lower.startsWith("assisted") ||
                                    lower.startsWith("involved in");

                boolean lacksMetrics = !metricPattern.matcher(trimmed).find();

                if (isPassive || lacksMetrics) {
                    bullets.add(trimmed);
                }
            }

            if (bullets.size() >= 3) break;
        }

        return bullets;
    }
}

