package com.ats.auth.controller;

import com.ats.auth.dto.AssessmentHistoryDto;
import com.ats.auth.dto.AuthConfigDto;
import com.ats.auth.dto.UserProfileDto;
import com.ats.auth.dto.LocalLoginRequest;
import com.ats.auth.dto.LocalRegisterRequest;
import com.ats.auth.service.AuthService;
import com.ats.auth.service.LocalAuthService;
import jakarta.validation.Valid;
import com.ats.programs.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final LocalAuthService localAuthService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<Map<String, String>>> register(@Valid @RequestBody LocalRegisterRequest request) {
        String token = localAuthService.register(request.name(), request.email(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(Map.of("token", token)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, String>>> login(@Valid @RequestBody LocalLoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
            Map.of("token", localAuthService.login(request.email(), request.password()))));
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<AuthConfigDto>> getPublicConfig() {
        return ResponseEntity.ok(ApiResponse.success(authService.getPublicAuthConfig()));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserProfileDto>> getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Authentication required."));
        }
        return ResponseEntity.ok(ApiResponse.success(authService.getOrSyncProfile(jwt)));
    }

    @GetMapping("/my-assessments")
    public ResponseEntity<ApiResponse<List<AssessmentHistoryDto>>> getMyAssessments(@AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Authentication required."));
        }
        return ResponseEntity.ok(ApiResponse.success(authService.getMyAssessments(jwt)));
    }
}
