package com.ats.auth.service;

import com.ats.auth.AuthProperties;
import com.ats.auth.dto.AssessmentHistoryDto;
import com.ats.auth.dto.AuthConfigDto;
import com.ats.auth.dto.UserProfileDto;
import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.common.exception.ApiException;
import com.ats.resumes.entity.ResumeAssessment;
import com.ats.resumes.repository.ResumeAssessmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthProperties authProperties;
    private final UserAccountRepository userAccountRepository;
    private final ResumeAssessmentRepository resumeAssessmentRepository;

    public AuthConfigDto getPublicAuthConfig() {
        return new AuthConfigDto(
            authProperties.getGoogle().isConfigured() ? authProperties.getGoogle().getClientId().trim() : null,
            authProperties.getProviders().entrySet().stream()
            .filter(entry -> entry.getValue().isConfigured())
            .map(entry -> new AuthConfigDto.ProviderDto(entry.getKey(), entry.getValue().getName()))
            .toList());
    }

    /** The account decides what a person may do, so a changed role works at once and not only after a new sign-in. */
    @Transactional(readOnly = true)
    public Optional<UserAccount> findByToken(Jwt jwt) {
        return userAccountRepository.findBySubject(jwt.getSubject());
    }

    @Transactional(readOnly = true)
    public Optional<UserAccount> findSignedInUser(Authentication authentication) {
        return authentication instanceof JwtAuthenticationToken token ? findByToken(token.getToken()) : Optional.empty();
    }

    @Transactional(readOnly = true)
    public UserProfileDto getProfile(Jwt jwt) {
        UserAccount user = findByToken(jwt)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in first."));
        return UserProfileDto.builder()
            .id(user.getId())
            .subject(user.getSubject())
            .email(user.getEmail())
            .displayName(user.getDisplayName())
            .role(user.getRole())
            .admin("ADMIN".equalsIgnoreCase(user.getRole()))
            .lastLoginAt(user.getLastLoginAt())
            .build();
    }

    @Transactional(readOnly = true)
    public List<AssessmentHistoryDto> getMyAssessments(Jwt jwt) {
        return findByToken(jwt)
            .map(user -> resumeAssessmentRepository.findTop20ByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toHistoryDto)
                .toList())
            .orElse(List.of());
    }

    private AssessmentHistoryDto toHistoryDto(ResumeAssessment assessment) {
        String fileName = assessment.getResumeFile() != null
            ? assessment.getResumeFile().getFileName() : "resume.pdf";
        String programTitle = assessment.getRecommendedProgram() != null
            ? assessment.getRecommendedProgram().getTitle() : null;
        return AssessmentHistoryDto.builder()
            .token(assessment.getPublicToken())
            .fileName(fileName)
            .targetRole(assessment.getTargetRole())
            .overallScore(assessment.getOverallScore())
            .passing(assessment.getOverallScore() != null && assessment.getOverallScore() >= 75)
            .recommendedProgramTitle(programTitle)
            .createdAt(assessment.getCreatedAt())
            .build();
    }
}
