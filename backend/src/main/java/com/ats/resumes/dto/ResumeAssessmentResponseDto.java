package com.ats.resumes.dto;

import com.ats.programs.dto.ProgramSummaryDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeAssessmentResponseDto {
    private Long id;
    private String fileName;
    private String targetRole;
    private int overallScore;
    private boolean passing; // score >= 75
    private List<CategoryScoreDto> categoryScores;
    private ResumeFeedbackDto feedback;
    private ProgramSummaryDto recommendedProgram;
    private LocalDateTime createdAt;
}

