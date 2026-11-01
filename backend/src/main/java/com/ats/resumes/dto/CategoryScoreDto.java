package com.ats.resumes.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryScoreDto {
    private String categoryName;
    private int score;
    private int maxScore;
    private int percentage;
    private String status; // STRONG, AVERAGE, NEEDS_IMPROVEMENT
    private String feedback;
}

