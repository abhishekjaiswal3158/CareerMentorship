package com.ats.resumes.controller;

import com.ats.auth.entity.UserAccount;
import com.ats.auth.service.AuthService;
import com.ats.programs.dto.ApiResponse;
import com.ats.resumes.dto.AiStatusDto;
import com.ats.resumes.dto.ResumeAssessmentResponseDto;
import com.ats.resumes.service.ResumeAssessmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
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

    @GetMapping("/{token:[0-9a-f-]{36}}")
    public ResponseEntity<ApiResponse<ResumeAssessmentResponseDto>> getAssessment(
            @PathVariable String token, Authentication authentication) {
        UserAccount viewer = authService.syncAuthenticatedUser(authentication).orElse(null);
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(ApiResponse.success(assessmentService.getAssessment(token, viewer)));
    }

    @DeleteMapping("/{token:[0-9a-f-]{36}}")
    public ResponseEntity<ApiResponse<Void>> deleteAssessment(@PathVariable String token, Authentication authentication) {
        assessmentService.deleteAssessment(token, authService.syncAuthenticatedUser(authentication).orElse(null));
        return ResponseEntity.ok(ApiResponse.success("The report and resume were deleted", null));
    }
}
