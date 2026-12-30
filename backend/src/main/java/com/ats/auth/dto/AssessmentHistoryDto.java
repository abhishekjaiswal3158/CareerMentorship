package com.ats.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssessmentHistoryDto {
    private String token;
    private String fileName;
    private String targetRole;
    private Integer overallScore;
    private boolean passing;
    private String recommendedProgramTitle;
    private LocalDateTime createdAt;
}
