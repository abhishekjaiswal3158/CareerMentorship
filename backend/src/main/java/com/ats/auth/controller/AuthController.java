package com.ats.auth.controller;

import com.ats.auth.dto.AssessmentHistoryDto;
import com.ats.auth.dto.AuthConfigDto;
import com.ats.auth.dto.UserProfileDto;
import com.ats.auth.dto.GoogleSignInRequest;
import com.ats.auth.dto.SessionRequest;
import com.ats.auth.service.AuthService;
import com.ats.auth.service.GoogleSignInService;
import com.ats.auth.service.ProviderSignInService;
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
    private final GoogleSignInService googleSignInService;
    private final ProviderSignInService providerSignInService;

    /** Google's own window gave the browser a signed note. Checks it and starts a session. */
    @PostMapping("/google")
    public ResponseEntity<ApiResponse<Map<String, String>>> google(@Valid @RequestBody GoogleSignInRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
            Map.of("token", googleSignInService.signIn(request.credential(), request.verifier()))));
    }

    /** Last step of signing in with a service such as Keycloak: swaps the one-time code for a session. */
    @PostMapping("/session")
    public ResponseEntity<ApiResponse<Map<String, String>>> session(@Valid @RequestBody SessionRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
            Map.of("token", providerSignInService.exchange(request.code(), request.verifier()))));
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
        return ResponseEntity.ok(ApiResponse.success(authService.getProfile(jwt)));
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
