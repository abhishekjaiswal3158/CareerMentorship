package com.ats.resumes.controller;

import com.ats.auth.entity.UserAccount;
import com.ats.auth.service.AuthService;
import com.ats.programs.dto.ApiResponse;
import com.ats.resumes.dto.AiStatusDto;
import com.ats.resumes.dto.ResumeAssessmentResponseDto;
import com.ats.resumes.service.ResumeAssessmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/resume-assessments")
@RequiredArgsConstructor
public class ResumeAssessmentController {

    private final ResumeAssessmentService assessmentService;
    private final AuthService authService;

    @GetMapping("/ai-status")
    public ResponseEntity<ApiResponse<AiStatusDto>> getAiStatus() {
        return ResponseEntity.ok(ApiResponse.success(assessmentService.getAiStatus()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ResumeAssessmentResponseDto>> submitResumeForAssessment(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "targetRole", required = false, defaultValue = "Full Stack Developer") String targetRole,
            @RequestParam(value = "jobDescription", required = false) String jobDescription,
            Authentication authentication) {

        UserAccount currentUser = authService.syncAuthenticatedUser(authentication).orElse(null);
        ResumeAssessmentResponseDto result = assessmentService.assessResume(file, targetRole, jobDescription, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Resume assessed successfully", result));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<ResumeAssessmentResponseDto>> getAssessmentById(@PathVariable Long id) {
        ResumeAssessmentResponseDto result = assessmentService.getAssessmentById(id);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
