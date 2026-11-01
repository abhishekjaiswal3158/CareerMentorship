package com.ats.resumes.service;

import com.ats.common.exception.ResourceNotFoundException;
import com.ats.programs.dto.ProgramSummaryDto;
import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import com.ats.resumes.ai.ResumeRewriteService;
import com.ats.resumes.dto.ResumeAssessmentResponseDto;
import com.ats.resumes.dto.ResumeFeedbackDto;
import com.ats.resumes.entity.ResumeAssessment;
import com.ats.resumes.entity.ResumeFile;
import com.ats.resumes.repository.ResumeAssessmentRepository;
import com.ats.resumes.repository.ResumeFileRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResumeAssessmentService {

    private final ResumeParserService parserService;
    private final ResumeScoringService scoringService;
    private final ResumeFileRepository fileRepository;
    private final ResumeAssessmentRepository assessmentRepository;
    private final ProgramRepository programRepository;
    private final ResumeRewriteService rewriteService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ResumeAssessmentResponseDto assessResume(MultipartFile file, String targetRole, String customJobDescription) {
        if (targetRole == null || targetRole.isBlank()) {
            targetRole = "Full Stack Developer";
        }

        // 1. Extract and validate text
        String extractedText = parserService.extractText(file);

        // 2. Save ResumeFile record
        ResumeFile resumeFile = ResumeFile.builder()
            .fileName(file.getOriginalFilename())
            .fileType(file.getContentType() != null ? file.getContentType() : "application/octet-stream")
            .fileSize(file.getSize())
            .textContent(extractedText)
            .processingStatus("COMPLETED")
            .build();
        resumeFile = fileRepository.save(resumeFile);

        // 3. Evaluate scoring rubric (Tier 1 Heuristics)
        ResumeScoringService.ScoringResult result = scoringService.evaluate(extractedText, targetRole, customJobDescription);

        // 3.1. Hybrid AI Tier 2: Generate Personalized Bullet Point Makeovers
        try {
            com.ats.resumes.ai.ResumeRewriteService.RewriteResult rewriteResult = rewriteService.generateMakeovers(extractedText, targetRole, customJobDescription);
            result.feedback().setBulletRewrites(rewriteResult.rewrites());
            result.feedback().setAiPowered(rewriteResult.aiPowered());
            result.feedback().setAiProvider(rewriteResult.aiProvider());
        } catch (Exception e) {
            log.warn("Failed to generate rewrites: {}", e.getMessage());
        }

        // 4. Find matching recommended program
        Program recommendedProgram = null;
        List<Program> matchingPrograms = programRepository.findByPublishedTrueAndCategory(result.recommendedProgramCategory());
        if (!matchingPrograms.isEmpty()) {
            recommendedProgram = matchingPrograms.get(0);
        } else {
            List<Program> allPublished = programRepository.findByPublishedTrue();
            if (!allPublished.isEmpty()) {
                recommendedProgram = allPublished.get(0);
            }
        }

        // 5. Save Assessment
        String feedbackJson;
        try {
            feedbackJson = objectMapper.writeValueAsString(result.feedback());
        } catch (Exception e) {
            log.error("Failed to serialize feedback to JSON", e);
            feedbackJson = "{}";
        }

        ResumeAssessment assessment = ResumeAssessment.builder()
            .resumeFile(resumeFile)
            .targetRole(targetRole)
            .jobDescription(customJobDescription)
            .overallScore(result.overallScore())
            .structureScore(result.structureScore())
            .skillsScore(result.skillsScore())
            .experienceScore(result.experienceScore())
            .projectsScore(result.projectsScore())
            .alignmentScore(result.alignmentScore())
            .completenessScore(result.completenessScore())
            .feedbackJson(feedbackJson)
            .recommendedProgram(recommendedProgram)
            .build();
        assessment = assessmentRepository.save(assessment);

        return toDto(assessment, result.feedback(), result.categoryScores(), recommendedProgram);
    }

    @Transactional(readOnly = true)
    public ResumeAssessmentResponseDto getAssessmentById(Long id) {
        ResumeAssessment assessment = assessmentRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Resume assessment not found with ID: " + id));

        ResumeFeedbackDto feedback;
        try {
            feedback = objectMapper.readValue(assessment.getFeedbackJson(), ResumeFeedbackDto.class);
        } catch (Exception e) {
            log.error("Failed to deserialize feedback JSON", e);
            feedback = new ResumeFeedbackDto();
        }

        // Recompute category breakdown for representation
        ResumeScoringService.ScoringResult recomputed = scoringService.evaluate(
            assessment.getResumeFile().getTextContent(),
            assessment.getTargetRole(),
            assessment.getJobDescription()
        );

        return toDto(assessment, feedback, recomputed.categoryScores(), assessment.getRecommendedProgram());
    }

    private ResumeAssessmentResponseDto toDto(ResumeAssessment assessment,
                                              ResumeFeedbackDto feedback,
                                              List<com.ats.resumes.dto.CategoryScoreDto> categoryScores,
                                              Program recommendedProgram) {
        ProgramSummaryDto programDto = null;
        if (recommendedProgram != null) {
            programDto = ProgramSummaryDto.builder()
                .id(recommendedProgram.getId())
                .title(recommendedProgram.getTitle())
                .category(recommendedProgram.getCategory())
                .description(recommendedProgram.getDescription())
                .price(recommendedProgram.getPrice())
                .currency(recommendedProgram.getCurrency())
                .durationInWeeks(recommendedProgram.getDurationInWeeks())
                .directEnrollmentEnabled(recommendedProgram.isDirectEnrollmentEnabled())
                .build();
        }

        return ResumeAssessmentResponseDto.builder()
            .id(assessment.getId())
            .fileName(assessment.getResumeFile() != null ? assessment.getResumeFile().getFileName() : "resume.pdf")
            .targetRole(assessment.getTargetRole())
            .overallScore(assessment.getOverallScore())
            .passing(assessment.getOverallScore() >= 75)
            .categoryScores(categoryScores)
            .feedback(feedback)
            .recommendedProgram(programDto)
            .createdAt(assessment.getCreatedAt())
            .build();
    }
}

