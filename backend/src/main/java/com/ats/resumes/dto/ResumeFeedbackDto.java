package com.ats.resumes.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeFeedbackDto {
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
    private boolean aiPowered;
    private String aiProvider;
}

