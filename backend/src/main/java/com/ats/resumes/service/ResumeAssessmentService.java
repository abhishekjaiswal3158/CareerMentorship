package com.ats.resumes.service;

import com.ats.auth.entity.UserAccount;
import com.ats.auth.service.CurrentUserService;
import com.ats.common.exception.ApiException;
import com.ats.programs.dto.ProgramSummaryDto;
import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import com.ats.resumes.ai.AiProperties;
import com.ats.resumes.ai.LlmClientService;
import com.ats.resumes.ai.LlmResumeAssessmentService;
import com.ats.resumes.ai.ResumeRewriteService;
import com.ats.resumes.dto.AiStatusDto;
import com.ats.resumes.dto.CategoryScoreDto;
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
import java.util.Optional;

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
    private final LlmResumeAssessmentService llmAssessmentService;
    private final LlmClientService llmClientService;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;

    public AiStatusDto getAiStatus() {
        return AiStatusDto.builder()
            .aiEnabled(aiProperties.isEnabled())
            .aiConfigured(llmClientService.isConfigured())
            .provider(llmClientService.resolveProvider())
            .model(llmClientService.getActiveModel())
            .build();
    }

    @Transactional
    public ResumeAssessmentResponseDto assessResume(MultipartFile file, String targetRole, String customJobDescription) {
        return assessResume(file, targetRole, customJobDescription, null);
    }

    @Transactional
    public ResumeAssessmentResponseDto assessResume(MultipartFile file, String targetRole, String customJobDescription, UserAccount user) {
        final String effectiveRole = (targetRole == null || targetRole.isBlank())
            ? "Full Stack Developer"
            : targetRole;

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

        // 3. Evaluate Tier 1 deterministic scoring rubric
        ResumeScoringService.ScoringResult tier1Result = scoringService.evaluate(extractedText, effectiveRole, customJobDescription);

        // 3.1. Evaluate Tier 2 Full Hybrid LLM Assessment (Google Gemini)
        LlmResumeAssessmentService.AssessmentOutcome llmOutcome = llmAssessmentService
            .enhanceAssessmentWithOutcome(extractedText, effectiveRole, customJobDescription, tier1Result);
        ResumeScoringService.ScoringResult finalResult = llmOutcome.result()
            .orElseGet(() -> buildHeuristicFallbackResult(
                extractedText, effectiveRole, customJobDescription, tier1Result, llmOutcome.aiNotice()));

        // Ensure bullet rewrites are always present
        if (finalResult.feedback().getBulletRewrites() == null || finalResult.feedback().getBulletRewrites().isEmpty()) {
            ResumeRewriteService.RewriteResult fallbackRewrites = rewriteService.generateRuleBasedFallback(extractedText, effectiveRole);
            finalResult.feedback().setBulletRewrites(fallbackRewrites.rewrites());
        }

        // Ensure categoryScores snapshot is stored for faithful GET retrieval
        if (finalResult.feedback().getCategoryScoresSnapshot() == null || finalResult.feedback().getCategoryScoresSnapshot().isEmpty()) {
            finalResult.feedback().setCategoryScoresSnapshot(finalResult.categoryScores());
        }

        // 4. Find matching recommended program
        Program recommendedProgram = resolveRecommendedProgram(finalResult.recommendedProgramCategory());

        // 5. Save Assessment
        String feedbackJson;
        try {
            feedbackJson = objectMapper.writeValueAsString(finalResult.feedback());
        } catch (Exception e) {
            log.error("Failed to serialize feedback to JSON", e);
            feedbackJson = "{}";
        }

        ResumeAssessment assessment = ResumeAssessment.builder()
            .resumeFile(resumeFile)
            .targetRole(effectiveRole)
            .jobDescription(customJobDescription)
            .overallScore(finalResult.overallScore())
            .structureScore(finalResult.structureScore())
            .skillsScore(finalResult.skillsScore())
            .experienceScore(finalResult.experienceScore())
            .projectsScore(finalResult.projectsScore())
            .alignmentScore(finalResult.alignmentScore())
            .completenessScore(finalResult.completenessScore())
            .feedbackJson(feedbackJson)
            .recommendedProgram(recommendedProgram)
            .user(user)
            .build();
        assessment = assessmentRepository.save(assessment);

        return toDto(assessment, finalResult.feedback(), finalResult.categoryScores(), recommendedProgram);
    }

    @Transactional(readOnly = true)
    public ResumeAssessmentResponseDto getAssessment(String token, UserAccount viewer) {
        ResumeAssessment assessment = findForViewer(token, viewer);

        ResumeFeedbackDto feedback;
        try {
            feedback = objectMapper.readValue(assessment.getFeedbackJson(), ResumeFeedbackDto.class);
        } catch (Exception e) {
            log.error("Failed to deserialize feedback JSON", e);
            feedback = new ResumeFeedbackDto();
        }

        List<CategoryScoreDto> categoryScores = feedback.getCategoryScoresSnapshot();
        if (categoryScores == null || categoryScores.isEmpty()) {
            categoryScores = scoringService.evaluate(
                assessment.getResumeFile().getTextContent(),
                assessment.getTargetRole(),
                assessment.getJobDescription()
            ).categoryScores();
        }

        return toDto(assessment, feedback, categoryScores, assessment.getRecommendedProgram());
    }

    /** Deletes the report together with the resume it came from. */
    @Transactional
    public void deleteAssessment(String token, UserAccount viewer) {
        delete(findForViewer(token, viewer));
    }

    public void delete(ResumeAssessment assessment) {
        ResumeFile file = assessment.getResumeFile();
        assessmentRepository.delete(assessment);
        assessmentRepository.flush();
        if (file != null) {
            fileRepository.delete(file);
        }
    }

    /**
     * A report saved to an account opens only for its owner or an admin. A report made without an
     * account opens for whoever has its private link. Both failures look the same from outside.
     */
    private ResumeAssessment findForViewer(String token, UserAccount viewer) {
        ResumeAssessment assessment = assessmentRepository.findByPublicToken(token)
            .orElseThrow(() -> ApiException.notFound("This resume report was not found."));
        UserAccount owner = assessment.getUser();
        if (owner != null && !CurrentUserService.isAdmin(viewer)
                && (viewer == null || !owner.getId().equals(viewer.getId()))) {
            throw ApiException.notFound("This resume report was not found.");
        }
        return assessment;
    }

    private ResumeScoringService.ScoringResult buildHeuristicFallbackResult(
            String extractedText,
            String targetRole,
            String customJobDescription,
            ResumeScoringService.ScoringResult tier1Result,
            String aiNotice) {

        ResumeFeedbackDto fb = tier1Result.feedback();
        fb.setExecutiveSummary(
            String.format("Your resume scored %d/100 for %s using our deterministic ATS rubric (%d words, %d matched core keywords). %s",
                tier1Result.overallScore(),
                targetRole,
                fb.getWordCount(),
                fb.getMatchedKeywords().size(),
                tier1Result.overallScore() >= 75
                    ? "Your fundamentals are solid and ready for targeted refinements."
                    : "Addressing the missing keywords and quantifiable impact bullets below will significantly boost recruiter shortlisting.")
        );
        fb.setRoleFitSummary(
            (customJobDescription != null && !customJobDescription.isBlank())
                ? "Evaluated using keyword overlap against your custom Job Description and " + targetRole + " rubric."
                : "Evaluated against the standard industry skill profile for " + targetRole + "."
        );

        ResumeRewriteService.RewriteResult fallbackRewrites = rewriteService.generateRuleBasedFallback(extractedText, targetRole);
        fb.setBulletRewrites(fallbackRewrites.rewrites());
        fb.setAiPowered(false);
        fb.setAiProvider(fallbackRewrites.aiProvider());
        fb.setAiModel("heuristic-v1");
        fb.setAiNotice(aiNotice);
        fb.setCategoryScoresSnapshot(tier1Result.categoryScores());

        return tier1Result;
    }

    private Program resolveRecommendedProgram(String category) {
        List<Program> matchingPrograms = programRepository.findByPublishedTrueAndCategory(category);
        if (!matchingPrograms.isEmpty()) {
            return matchingPrograms.get(0);
        }
        List<Program> allPublished = programRepository.findByPublishedTrue();
        return allPublished.isEmpty() ? null : allPublished.get(0);
    }

    private ResumeAssessmentResponseDto toDto(ResumeAssessment assessment,
                                              ResumeFeedbackDto feedback,
                                              List<CategoryScoreDto> categoryScores,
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
            .token(assessment.getPublicToken())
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
