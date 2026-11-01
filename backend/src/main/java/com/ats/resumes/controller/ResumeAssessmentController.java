package com.ats.resumes.controller;

import com.ats.programs.dto.ApiResponse;
import com.ats.resumes.dto.ResumeAssessmentResponseDto;
import com.ats.resumes.service.ResumeAssessmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/resume-assessments")
@RequiredArgsConstructor
public class ResumeAssessmentController {

    private final ResumeAssessmentService assessmentService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ResumeAssessmentResponseDto>> submitResumeForAssessment(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "targetRole", required = false, defaultValue = "Full Stack Developer") String targetRole,
            @RequestParam(value = "jobDescription", required = false) String jobDescription) {

        ResumeAssessmentResponseDto result = assessmentService.assessResume(file, targetRole, jobDescription);
        return ResponseEntity.ok(ApiResponse.success("Resume assessed successfully", result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ResumeAssessmentResponseDto>> getAssessmentById(@PathVariable Long id) {
        ResumeAssessmentResponseDto result = assessmentService.getAssessmentById(id);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

