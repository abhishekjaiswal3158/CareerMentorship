package com.ats.resumes.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ResumeFeedbackDto {
    private String executiveSummary;
    private String roleFitSummary;
    private List<String> strengths;
    private List<String> gaps;
    private List<String> prioritizedSuggestions;
    private List<String> matchedKeywords;
    private List<String> missingKeywords;
    private int wordCount;
    private int estimatedYearsExperience;
    private String thresholdGuidance; // High impact advice based on >=75 or <75
    private String rubricDisclaimer;
    private List<BulletRewriteDto> bulletRewrites;
    private List<CategoryScoreDto> categoryScoresSnapshot;
    private boolean aiPowered;
    private String aiProvider;
    private String aiModel;
    private String aiNotice;
}
