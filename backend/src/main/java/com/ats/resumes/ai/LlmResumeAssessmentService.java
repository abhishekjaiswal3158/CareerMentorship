package com.ats.resumes.ai;

import com.ats.resumes.dto.BulletRewriteDto;
import com.ats.resumes.dto.CategoryScoreDto;
import com.ats.resumes.dto.ResumeFeedbackDto;
import com.ats.resumes.service.ResumeScoringService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class LlmResumeAssessmentService {

    private static final int MAX_RESUME_CHARS = 12000;
    private static final int MAX_JD_CHARS = 4000;
    private static final Set<String> VALID_PROGRAM_CATEGORIES = Set.of(
        "FIRST_IT_JOB", "JOB_SWITCH", "CAREER_GROWTH"
    );

    private final LlmClientService llmClientService;
    private final ObjectMapper objectMapper;

    public record AssessmentOutcome(
        Optional<ResumeScoringService.ScoringResult> result,
        String aiNotice
    ) {}

    public Optional<ResumeScoringService.ScoringResult> enhanceAssessment(
            String resumeText,
            String targetRole,
            String customJobDescription,
            ResumeScoringService.ScoringResult tier1Result) {
        return enhanceAssessmentWithOutcome(resumeText, targetRole, customJobDescription, tier1Result).result();
    }

    public AssessmentOutcome enhanceAssessmentWithOutcome(
            String resumeText,
            String targetRole,
            String customJobDescription,
            ResumeScoringService.ScoringResult tier1Result) {

        if (!llmClientService.isConfigured()) {
            return new AssessmentOutcome(Optional.empty(), null);
        }

        String systemPrompt = buildSystemPrompt();
        String userPrompt = buildUserPrompt(resumeText, targetRole, customJobDescription, tier1Result);

        LlmClientService.LlmCallOutcome outcome = llmClientService.generateDetailed(systemPrompt, userPrompt);
        if (outcome.result().isEmpty()) {
            return new AssessmentOutcome(Optional.empty(), outcome.failureReason());
        }

        LlmClientService.LlmResult llmResult = outcome.result().get();

        try {
            JsonNode root = objectMapper.readTree(llmResult.content());
            if (!root.isObject()) {
                log.warn("LLM returned non-object JSON for resume assessment");
                return new AssessmentOutcome(Optional.empty(),
                    "Live AI response format was unexpected. Showing deterministic ATS rubric results.");
            }

            return new AssessmentOutcome(
                Optional.of(mergeResults(root, targetRole, customJobDescription, tier1Result, llmResult)),
                null
            );
        } catch (Exception e) {
            log.warn("Failed to parse LLM assessment JSON, falling back to Tier 1 heuristics: {}", e.getMessage());
            return new AssessmentOutcome(Optional.empty(),
                "Live AI response could not be parsed cleanly. Showing deterministic ATS rubric results.");
        }
    }

    private String buildSystemPrompt() {
        return """
            You are an expert IT Career Mentor, Technical Recruiter, and ATS Resume Reviewer.
            Evaluate the candidate's resume text against the specified target role (and optional job description).

            STRICT GROUNDING & HONESTY RULES:
            1. Never fabricate or claim the candidate possesses skills, jobs, companies, degrees, projects, or metrics not present in the resume text.
            2. Base strengths and gaps strictly on evidence in the resume text.
            3. In bulletRewrites, select real weak/passive bullets from the resume (or typical phrasing patterns found in it) and rewrite them in Google XYZ format ("Accomplished [X] as measured by [Y], by doing [Z]"). Use bracketed placeholders like [X%] or [N users] for any missing numbers so the candidate can fill in their real figures. Clearly label them as suggested phrasing.
            4. Scoring Rubric (total 100):
               - structure (0-20): clarity, standard sections, scannability, concise length
               - skills (0-25): technical depth and relevant role keywords
               - experience (0-20): strong action verbs, ownership, measurable outcomes
               - projects (0-15): practical projects, architecture depth, GitHub/live evidence
               - alignment (0-15): semantic fit with target role and job description (if provided)
               - completeness (0-5): contact details, LinkedIn/GitHub links, education
            5. Compute authentic integer scores within each rubric range strictly from the resume text (NEVER copy 0 from the schema template).
            6. PDF extraction may convert icon-font glyphs into symbols (e.g., ï, §, z) next to LinkedIn slugs, GitHub handles, or dates — recognize valid contact details, usernames, and handles present in the text.
            7. Program recommendation guide: FIRST_IT_JOB (0-1 yrs / fresher), JOB_SWITCH (1-5 yrs / role switch), CAREER_GROWTH (5+ yrs / senior/lead/architect).

            Return ONLY a valid JSON object matching this exact schema:
            {
              "executiveSummary": "2-3 concise sentences summarizing readiness, biggest strength, and top area to improve.",
              "roleFitSummary": "2 sentences explaining how well the resume aligns with the target role and provided job description.",
              "categoryEvaluations": {
                "structure": { "score": 0, "feedback": "1 concise sentence" },
                "skills": { "score": 0, "feedback": "1 concise sentence" },
                "experience": { "score": 0, "feedback": "1 concise sentence" },
                "projects": { "score": 0, "feedback": "1 concise sentence" },
                "alignment": { "score": 0, "feedback": "1 concise sentence" },
                "completeness": { "score": 0, "feedback": "1 concise sentence" }
              },
              "strengths": ["3 to 5 specific grounded strengths"],
              "gaps": ["3 to 5 specific actionable gaps"],
              "prioritizedSuggestions": ["3 to 5 prioritized recommendations, highest impact first"],
              "additionalMatchedKeywords": ["relevant technical skills found in resume"],
              "missingKeywords": ["important role/JD skills missing from resume"],
              "estimatedYearsExperience": 0,
              "recommendedProgramCategory": "FIRST_IT_JOB | JOB_SWITCH | CAREER_GROWTH",
              "bulletRewrites": [
                {
                  "original": "Exact weak bullet or sentence from the resume",
                  "improved": "Suggested Google XYZ rewrite with [X%] placeholders where metrics are missing",
                  "explanation": "Why this phrasing improves ATS and recruiter conversion"
                }
              ]
            }
            """;
    }

    private String buildUserPrompt(
            String resumeText,
            String targetRole,
            String customJd,
            ResumeScoringService.ScoringResult tier1) {

        String safeResume = truncate(resumeText, MAX_RESUME_CHARS);
        String safeJd = (customJd != null && !customJd.isBlank())
            ? truncate(customJd.trim(), MAX_JD_CHARS)
            : "None provided (evaluate against general industry profile for " + targetRole + ")";

        return String.format("""
            Target Role: %s
            Job Description:
            %s

            Document Word Count: %d

            Candidate Resume Text:
            %s
            """,
            targetRole,
            safeJd,
            tier1.feedback().getWordCount(),
            safeResume
        );
    }

    private ResumeScoringService.ScoringResult mergeResults(
            JsonNode root,
            String targetRole,
            String customJd,
            ResumeScoringService.ScoringResult tier1,
            LlmClientService.LlmResult llmResult) {

        JsonNode cats = root.path("categoryEvaluations");

        int structureScore = resolveLlmScore(tier1.structureScore(), cats.path("structure").path("score"), 20);
        int skillsScore = resolveLlmScore(tier1.skillsScore(), cats.path("skills").path("score"), 25);
        int experienceScore = resolveLlmScore(tier1.experienceScore(), cats.path("experience").path("score"), 20);
        int projectsScore = resolveLlmScore(tier1.projectsScore(), cats.path("projects").path("score"), 15);
        int alignmentScore = resolveLlmScore(tier1.alignmentScore(), cats.path("alignment").path("score"), 15);
        int completenessScore = resolveLlmScore(tier1.completenessScore(), cats.path("completeness").path("score"), 5);

        int overallScore = Math.max(0, Math.min(100,
            structureScore + skillsScore + experienceScore + projectsScore + alignmentScore + completenessScore));

        List<CategoryScoreDto> categoryScores = List.of(
            buildCategory("Structure & Readability", structureScore, 20, cats.path("structure").path("feedback").asText("")),
            buildCategory("Technical Skills & Keywords", skillsScore, 25, cats.path("skills").path("feedback").asText("")),
            buildCategory("Experience & Measurable Impact", experienceScore, 20, cats.path("experience").path("feedback").asText("")),
            buildCategory("Projects & Practical Evidence", projectsScore, 15, cats.path("projects").path("feedback").asText("")),
            buildCategory("Role & JD Alignment", alignmentScore, 15, cats.path("alignment").path("feedback").asText("")),
            buildCategory("Completeness & Consistency", completenessScore, 5, cats.path("completeness").path("feedback").asText(""))
        );

        List<String> strengths = readStringList(root.path("strengths"));
        if (strengths.isEmpty()) strengths = tier1.feedback().getStrengths();

        List<String> gaps = readStringList(root.path("gaps"));
        if (gaps.isEmpty()) gaps = tier1.feedback().getGaps();

        List<String> suggestions = readStringList(root.path("prioritizedSuggestions"));
        if (suggestions.isEmpty()) suggestions = tier1.feedback().getPrioritizedSuggestions();

        Set<String> matchedSet = new LinkedHashSet<>(tier1.feedback().getMatchedKeywords());
        matchedSet.addAll(readStringList(root.path("additionalMatchedKeywords")));

        Set<String> missingSet = new LinkedHashSet<>(readStringList(root.path("missingKeywords")));
        if (missingSet.isEmpty()) {
            missingSet.addAll(tier1.feedback().getMissingKeywords());
        } else {
            // Remove any keyword already matched
            matchedSet.forEach(m -> missingSet.removeIf(miss -> miss.equalsIgnoreCase(m)));
        }

        List<BulletRewriteDto> rewrites = new ArrayList<>();
        JsonNode rewritesNode = root.path("bulletRewrites");
        if (rewritesNode.isArray()) {
            try {
                rewrites = objectMapper.convertValue(rewritesNode, new TypeReference<>() {});
            } catch (Exception e) {
                log.warn("Failed to parse LLM bulletRewrites: {}", e.getMessage());
            }
        }

        String executiveSummary = textOrFallback(root.path("executiveSummary"),
            "AI diagnostic completed for " + targetRole + " with an overall hybrid score of " + overallScore + "/100.");
        String roleFitSummary = textOrFallback(root.path("roleFitSummary"),
            (customJd != null && !customJd.isBlank())
                ? "Evaluated semantically against your custom job description and target role requirements."
                : "Evaluated against standard industry expectations for " + targetRole + ".");

        int yearsExp = root.path("estimatedYearsExperience").isInt()
            ? Math.max(0, Math.min(40, root.path("estimatedYearsExperience").asInt()))
            : tier1.feedback().getEstimatedYearsExperience();

        String programCategory = root.path("recommendedProgramCategory").asText("").trim().toUpperCase(Locale.ROOT);
        if (!VALID_PROGRAM_CATEGORIES.contains(programCategory)) {
            programCategory = tier1.recommendedProgramCategory();
        }

        String thresholdGuidance = overallScore < 75
            ? "Your resume scored " + overallScore + "/100. Prioritize the top 3 high-impact improvements below to pass ATS screening and boost recruiter callbacks."
            : "Strong profile! Your resume scored " + overallScore + "/100, exceeding the 75-point threshold. Apply the polish recommendations below to stand out in top technical interviews.";

        ResumeFeedbackDto feedback = ResumeFeedbackDto.builder()
            .executiveSummary(executiveSummary)
            .roleFitSummary(roleFitSummary)
            .strengths(strengths)
            .gaps(gaps)
            .prioritizedSuggestions(suggestions)
            .matchedKeywords(new ArrayList<>(matchedSet))
            .missingKeywords(new ArrayList<>(missingSet))
            .wordCount(tier1.feedback().getWordCount())
            .estimatedYearsExperience(yearsExp)
            .thresholdGuidance(thresholdGuidance)
            .rubricDisclaimer("This score combines deterministic ATS heuristics with AI semantic analysis. " +
                "It is an internal resume-quality estimate and not an official ATS rating or guarantee of recruiter selection. " +
                "Suggested bullet rewrites are phrasing templates — verify all metrics with your actual experience.")
            .bulletRewrites(rewrites)
            .categoryScoresSnapshot(categoryScores)
            .aiPowered(true)
            .aiProvider(llmResult.provider())
            .aiModel(llmResult.model())
            .build();

        return new ResumeScoringService.ScoringResult(
            overallScore,
            structureScore,
            skillsScore,
            experienceScore,
            projectsScore,
            alignmentScore,
            completenessScore,
            categoryScores,
            feedback,
            programCategory
        );
    }

    private int resolveLlmScore(int tier1FallbackScore, JsonNode llmScoreNode, int maxScore) {
        if (llmScoreNode == null || llmScoreNode.isMissingNode() || llmScoreNode.isNull()) {
            return tier1FallbackScore;
        }
        int rawLlmScore;
        if (llmScoreNode.isNumber()) {
            rawLlmScore = llmScoreNode.asInt();
        } else if (llmScoreNode.isTextual()) {
            try {
                rawLlmScore = (int) Math.round(Double.parseDouble(llmScoreNode.asText().trim()));
            } catch (NumberFormatException e) {
                return tier1FallbackScore;
            }
        } else {
            return tier1FallbackScore;
        }
        return Math.max(0, Math.min(maxScore, rawLlmScore));
    }

    private CategoryScoreDto buildCategory(String name, int score, int max, String llmFeedback) {
        int pct = (int) Math.round(((double) score / max) * 100);
        String status = pct >= 75 ? "STRONG" : (pct >= 50 ? "AVERAGE" : "NEEDS_IMPROVEMENT");
        String feedback = (llmFeedback != null && !llmFeedback.isBlank())
            ? llmFeedback.trim()
            : switch (status) {
                case "STRONG" -> "Exceeds standard screening threshold.";
                case "AVERAGE" -> "Meets basic criteria with room for competitive improvement.";
                default -> "Below recommended benchmarks. Priority area for revision.";
            };

        return CategoryScoreDto.builder()
            .categoryName(name)
            .score(score)
            .maxScore(max)
            .percentage(pct)
            .status(status)
            .feedback(feedback)
            .build();
    }

    private List<String> readStringList(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                String val = item.asText("").trim();
                if (!val.isBlank()) {
                    list.add(val);
                }
            }
        }
        return list;
    }

    private String textOrFallback(JsonNode node, String fallback) {
        if (node != null && node.isTextual() && !node.asText().isBlank()) {
            return node.asText().trim();
        }
        return fallback;
    }

    private String truncate(String text, int maxChars) {
        if (text == null) return "";
        if (text.length() <= maxChars) return text;
        return text.substring(0, maxChars) + "\n...[truncated]";
    }
}
