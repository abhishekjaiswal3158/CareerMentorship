package com.ats.resumes.service;

import com.ats.resumes.dto.CategoryScoreDto;
import com.ats.resumes.dto.ResumeFeedbackDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class ResumeScoringService {

    // Role-specific keyword dictionaries
    private static final Map<String, List<String>> ROLE_KEYWORDS = new HashMap<>();

    static {
        ROLE_KEYWORDS.put("FULL_STACK", List.of(
            "Java", "Spring Boot", "React", "Angular", "TypeScript", "Node.js", "REST",
            "PostgreSQL", "MySQL", "MongoDB", "Docker", "Git", "Microservices", "CI/CD", "AWS"
        ));
        ROLE_KEYWORDS.put("BACKEND", List.of(
            "Java", "Spring Boot", "Go", "Python", "Distributed Systems", "PostgreSQL",
            "Redis", "Kafka", "Docker", "Kubernetes", "gRPC", "Microservices", "System Design", "AWS", "SQL"
        ));
        ROLE_KEYWORDS.put("FRONTEND", List.of(
            "JavaScript", "TypeScript", "React", "Angular", "Vue", "Next.js", "HTML5",
            "CSS3", "SCSS", "Redux", "Webpack", "Tailwind", "Responsive Design", "REST API", "Jest"
        ));
        ROLE_KEYWORDS.put("DEVOPS", List.of(
            "Kubernetes", "Docker", "AWS", "Terraform", "CI/CD", "Jenkins", "Ansible",
            "Linux", "Helm", "Prometheus", "Grafana", "Bash", "GitOps", "ArgoCD", "CloudFormation"
        ));
        ROLE_KEYWORDS.put("DATA_AI", List.of(
            "Python", "SQL", "Spark", "Kafka", "Pandas", "PyTorch", "TensorFlow",
            "Airflow", "Snowflake", "Databricks", "Machine Learning", "ETL", "Hadoop", "Scikit-Learn", "FastAPI"
        ));
        ROLE_KEYWORDS.put("LEADERSHIP", List.of(
            "System Design", "Architecture", "Sprint Planning", "Agile", "Mentorship",
            "Roadmap", "Code Review", "Cross-Functional", "Stakeholder Management", "Scalability", "Budget", "Strategy"
        ));
    }

    private static final List<String> ACTION_VERBS = List.of(
        "architected", "engineered", "implemented", "optimized", "spearheaded",
        "developed", "deployed", "designed", "reduced", "increased",
        "improved", "automated", "streamlined", "scaled", "led", "mentored"
    );

    public record ScoringResult(
        int overallScore,
        int structureScore,
        int skillsScore,
        int experienceScore,
        int projectsScore,
        int alignmentScore,
        int completenessScore,
        List<CategoryScoreDto> categoryScores,
        ResumeFeedbackDto feedback,
        String recommendedProgramCategory
    ) {}

    public ScoringResult evaluate(String resumeText, String targetRole, String customJobDescription) {
        String lowerText = resumeText.toLowerCase(Locale.ROOT);
        int wordCount = countWords(resumeText);

        List<String> strengths = new ArrayList<>();
        List<String> gaps = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        // 1. Structure & Readability (Max 20 pts)
        int structureScore = evaluateStructure(resumeText, lowerText, wordCount, strengths, gaps, suggestions);

        // 2. Technical Skills & Keywords (Max 25 pts)
        List<String> targetKeywords = getKeywordsForRole(targetRole);
        List<String> matchedKeywords = new ArrayList<>();
        List<String> missingKeywords = new ArrayList<>();
        int skillsScore = evaluateSkills(lowerText, targetKeywords, matchedKeywords, missingKeywords, strengths, gaps, suggestions);

        // 3. Experience & Measurable Achievements (Max 20 pts)
        int experienceScore = evaluateExperience(resumeText, lowerText, strengths, gaps, suggestions);

        // 4. Projects & Practical Evidence (Max 15 pts)
        int projectsScore = evaluateProjects(lowerText, strengths, gaps, suggestions);

        // 5. Alignment with Target Role / JD (Max 15 pts)
        int alignmentScore = evaluateAlignment(lowerText, targetRole, customJobDescription, strengths, gaps, suggestions);

        // 6. Completeness & Consistency (Max 5 pts)
        int completenessScore = evaluateCompleteness(resumeText, lowerText, strengths, gaps, suggestions);

        int overallScore = structureScore + skillsScore + experienceScore + projectsScore + alignmentScore + completenessScore;
        overallScore = Math.max(0, Math.min(100, overallScore));

        // Threshold behavior (FR-013)
        String thresholdGuidance;
        if (overallScore < 75) {
            thresholdGuidance = "Your resume currently scored " + overallScore + "/100. " +
                "To pass automated enterprise ATS filters and secure callbacks, prioritize addressing the top 3 high-impact gaps identified below.";
            // ensure top 3 suggestions are prioritized
            if (suggestions.size() < 3) {
                suggestions.add("Add quantified business outcomes (e.g. % performance increase, latency reduction) to your bullet points.");
                suggestions.add("Incorporate missing core technical keywords relevant to " + targetRole + ".");
                suggestions.add("Include direct GitHub project links and live demo credentials.");
            }
        } else {
            thresholdGuidance = "Outstanding! Your resume scored " + overallScore + "/100 and demonstrates strong ATS alignment. " +
                "Focus on the advanced polish recommendations below to stand out during high-bar engineering hiring rounds.";
        }

        // Recommended program determination (FR-014)
        String recommendedProgramCategory = determineRecommendedProgram(overallScore, lowerText);

        // Build CategoryScoreDtos
        List<CategoryScoreDto> categoryScoreDtos = List.of(
            buildCategoryDto("Structure & Readability", structureScore, 20),
            buildCategoryDto("Technical Skills & Keywords", skillsScore, 25),
            buildCategoryDto("Experience & Measurable Impact", experienceScore, 20),
            buildCategoryDto("Projects & Practical Evidence", projectsScore, 15),
            buildCategoryDto("Role & JD Alignment", alignmentScore, 15),
            buildCategoryDto("Completeness & Consistency", completenessScore, 5)
        );

        ResumeFeedbackDto feedback = ResumeFeedbackDto.builder()
            .strengths(strengths)
            .gaps(gaps)
            .prioritizedSuggestions(suggestions)
            .matchedKeywords(matchedKeywords)
            .missingKeywords(missingKeywords)
            .wordCount(wordCount)
            .estimatedYearsExperience(estimateYearsExperience(resumeText))
            .thresholdGuidance(thresholdGuidance)
            .rubricDisclaimer("This score is an internal heuristic estimate based on recruitment ATS standards. " +
                "It provides actionable improvement feedback and is not an official guarantee of job selection.")
            .build();

        return new ScoringResult(
            overallScore,
            structureScore,
            skillsScore,
            experienceScore,
            projectsScore,
            alignmentScore,
            completenessScore,
            categoryScoreDtos,
            feedback,
            recommendedProgramCategory
        );
    }

    private int evaluateStructure(String text, String lowerText, int wordCount,
                                  List<String> strengths, List<String> gaps, List<String> suggestions) {
        int score = 0;

        // Check essential section headers
        boolean hasExp = lowerText.contains("experience") || lowerText.contains("work history") || lowerText.contains("employment");
        boolean hasEdu = lowerText.contains("education") || lowerText.contains("academic") || lowerText.contains("university") || lowerText.contains("b.tech");
        boolean hasSkills = lowerText.contains("skills") || lowerText.contains("technologies") || lowerText.contains("technical stack");
        boolean hasContact = text.matches("(?i).*[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}.*") || lowerText.contains("@");

        if (hasExp) score += 5;
        if (hasEdu) score += 4;
        if (hasSkills) score += 4;
        if (hasContact) score += 3;

        // Word count evaluation (ideal between 350 and 1100 words)
        if (wordCount >= 350 && wordCount <= 1100) {
            score += 4;
            strengths.add("Optimal resume length (" + wordCount + " words), matching recruiter scanning habits.");
        } else if (wordCount < 300) {
            score += 1;
            gaps.add("Resume is too brief (" + wordCount + " words). Add more details to projects and experience.");
            suggestions.add("Expand bullet points to include problem context, tools used, and business outcomes.");
        } else {
            score += 2;
            gaps.add("Resume is overly long (" + wordCount + " words). Keep it concise and focused.");
            suggestions.add("Condense older responsibilities into high-impact summary statements.");
        }

        if (hasExp && hasEdu && hasSkills && hasContact) {
            strengths.add("Clear, standard section hierarchy recognized easily by ATS parsers.");
        } else {
            if (!hasSkills) {
                gaps.add("Missing a dedicated 'Technical Skills' section.");
                suggestions.add("Add a distinct 'Skills' section categorized by Languages, Frameworks, and Tools.");
            }
        }

        return Math.min(20, score);
    }

    private int evaluateSkills(String lowerText, List<String> targetKeywords,
                               List<String> matched, List<String> missing,
                               List<String> strengths, List<String> gaps, List<String> suggestions) {
        for (String kw : targetKeywords) {
            if (lowerText.contains(kw.toLowerCase(Locale.ROOT))) {
                matched.add(kw);
            } else {
                missing.add(kw);
            }
        }

        int total = targetKeywords.size();
        int matchedCount = matched.size();
        double ratio = total > 0 ? (double) matchedCount / total : 0.5;

        int score = (int) Math.round(ratio * 25.0);
        score = Math.min(25, Math.max(5, score));

        if (matchedCount >= 8) {
            strengths.add("Strong technical keyword density (" + matchedCount + " target keywords identified).");
        } else {
            gaps.add("Lacks critical target-role keywords (e.g. " + String.join(", ", missing.stream().limit(4).toList()) + ").");
            suggestions.add("Integrate missing role keywords into your project descriptions and skills section.");
        }

        return score;
    }

    private int evaluateExperience(String text, String lowerText,
                                   List<String> strengths, List<String> gaps, List<String> suggestions) {
        int score = 0;

        // Metric & quantifiable results detection (%, numbers, X%, $ or ₹, "reduced", "increased")
        Pattern metricPattern = Pattern.compile("(\\b\\d+([.,]\\d+)?\\s*(%|percent|ms|x|k|m|million|users|req/s)\\b|\\b(increased|reduced|decreased|accelerated|saved|scaled)\\b)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = metricPattern.matcher(text);
        int metricMatches = 0;
        while (matcher.find()) {
            metricMatches++;
        }

        if (metricMatches >= 4) {
            score += 10;
            strengths.add("Demonstrates measurable impact with quantified metrics and achievements.");
        } else if (metricMatches >= 1) {
            score += 6;
            suggestions.add("Quantify your achievements with concrete metrics (e.g., 'improved query performance by 40%').");
        } else {
            score += 2;
            gaps.add("Lacks measurable results or data-backed achievements.");
            suggestions.add("Adopt the Google XYZ formula: 'Accomplished [X] as measured by [Y], by doing [Z]'.");
        }

        // Action verbs detection
        int actionVerbCount = 0;
        for (String verb : ACTION_VERBS) {
            if (lowerText.contains(verb)) {
                actionVerbCount++;
            }
        }

        if (actionVerbCount >= 5) {
            score += 10;
            strengths.add("Utilizes strong action verbs (" + actionVerbCount + " dynamic verbs detected).");
        } else if (actionVerbCount >= 2) {
            score += 6;
        } else {
            score += 3;
            suggestions.add("Start bullet points with strong action verbs (e.g. Engineered, Architected, Automated).");
        }

        return Math.min(20, score);
    }

    private int evaluateProjects(String lowerText,
                                 List<String> strengths, List<String> gaps, List<String> suggestions) {
        int score = 0;

        boolean hasProjects = lowerText.contains("project") || lowerText.contains("portfolio") || lowerText.contains("open source");
        boolean hasLinks = lowerText.contains("github.com") || lowerText.contains("gitlab.com") || lowerText.contains("http") || lowerText.contains("demo");

        if (hasProjects) score += 8;
        if (hasLinks) score += 7;

        if (hasProjects && hasLinks) {
            strengths.add("Includes verifiable portfolio/project links (GitHub, live deployment, or demos).");
        } else if (hasProjects) {
            score += 2; // partial
            gaps.add("Projects lack direct links to source code or live deployments.");
            suggestions.add("Add clickable GitHub repositories and live demo links to your practical projects.");
        } else {
            gaps.add("No dedicated practical projects section detected.");
            suggestions.add("Include 2-3 substantial full-stack or backend projects highlighting architecture.");
        }

        return Math.min(15, score);
    }

    private int evaluateAlignment(String lowerText, String targetRole, String customJd,
                                  List<String> strengths, List<String> gaps, List<String> suggestions) {
        int score = 0;

        if (customJd != null && !customJd.isBlank()) {
            String[] jdWords = customJd.toLowerCase(Locale.ROOT).split("\\W+");
            Set<String> uniqueJdWords = new HashSet<>();
            for (String w : jdWords) {
                if (w.length() > 4) uniqueJdWords.add(w);
            }

            int overlap = 0;
            for (String w : uniqueJdWords) {
                if (lowerText.contains(w)) overlap++;
            }

            double matchRatio = uniqueJdWords.isEmpty() ? 0.6 : (double) overlap / uniqueJdWords.size();
            score = (int) Math.round(matchRatio * 15.0);
            score = Math.min(15, Math.max(5, score));
            strengths.add("Evaluated against your provided Custom Job Description with direct terminology matching.");
        } else {
            // General role profile matching
            String normalizedRole = targetRole.toLowerCase(Locale.ROOT);
            if (lowerText.contains(normalizedRole) || (normalizedRole.contains("developer") && lowerText.contains("developer"))) {
                score += 12;
                strengths.add("Good role profile alignment with " + targetRole + ".");
            } else {
                score += 8;
                suggestions.add("Clearly state your objective or title aligned with " + targetRole + " at the top.");
            }
        }

        return Math.min(15, score);
    }

    private int evaluateCompleteness(String text, String lowerText,
                                     List<String> strengths, List<String> gaps, List<String> suggestions) {
        int score = 0;

        // Check for email
        if (text.matches("(?i).*[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}.*")) score += 2;
        // Check for phone number
        if (text.matches(".*\\b\\+?\\d{1,3}[-.\\s]?\\(?\\d{3}\\)?[-.\\s]?\\d{3}[-.\\s]?\\d{4}\\b.*") || text.matches(".*\\b\\d{10}\\b.*")) score += 2;
        // Check for LinkedIn / GitHub
        if (lowerText.contains("linkedin") || lowerText.contains("github")) score += 1;

        if (score >= 4) {
            strengths.add("Complete candidate contact and professional profile details.");
        }

        return Math.min(5, score);
    }

    private CategoryScoreDto buildCategoryDto(String name, int score, int max) {
        int pct = (int) Math.round(((double) score / max) * 100);
        String status = pct >= 75 ? "STRONG" : (pct >= 50 ? "AVERAGE" : "NEEDS_IMPROVEMENT");
        String feedback = switch (status) {
            case "STRONG" -> "Exceeds standard screening threshold.";
            case "AVERAGE" -> "Meets basic criteria but has room for competitive improvement.";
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

    private List<String> getKeywordsForRole(String role) {
        String upper = role != null ? role.toUpperCase(Locale.ROOT) : "";
        if (upper.contains("FRONT")) return ROLE_KEYWORDS.get("FRONTEND");
        if (upper.contains("BACKEND")) return ROLE_KEYWORDS.get("BACKEND");
        if (upper.contains("DEVOPS") || upper.contains("CLOUD")) return ROLE_KEYWORDS.get("DEVOPS");
        if (upper.contains("DATA") || upper.contains("AI") || upper.contains("ML")) return ROLE_KEYWORDS.get("DATA_AI");
        if (upper.contains("LEAD") || upper.contains("MANAGER")) return ROLE_KEYWORDS.get("LEADERSHIP");
        return ROLE_KEYWORDS.get("FULL_STACK");
    }

    private String determineRecommendedProgram(int overallScore, String lowerText) {
        if (overallScore < 60 || lowerText.contains("fresher") || lowerText.contains("intern") || !lowerText.contains("years")) {
            return "FIRST_IT_JOB";
        } else if (lowerText.contains("lead") || lowerText.contains("manager") || lowerText.contains("senior") || lowerText.contains("architect")) {
            return "CAREER_GROWTH";
        }
        return "JOB_SWITCH";
    }

    private int estimateYearsExperience(String text) {
        Pattern pattern = Pattern.compile("(\\d+)\\+?\\s*years?\\s+(of\\s+)?(experience|exp)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (Exception ignored) {}
        }
        return 2;
    }

    private int countWords(String s) {
        if (s == null || s.isBlank()) return 0;
        return s.trim().split("\\s+").length;
    }
}

