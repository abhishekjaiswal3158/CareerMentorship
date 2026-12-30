package com.ats.auth.service;

import com.ats.auth.AuthProperties;
import com.ats.auth.dto.AssessmentHistoryDto;
import com.ats.auth.dto.AuthConfigDto;
import com.ats.auth.dto.UserProfileDto;
import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.resumes.entity.ResumeAssessment;
import com.ats.resumes.repository.ResumeAssessmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthProperties authProperties;
    private final UserAccountRepository userAccountRepository;
    private final ResumeAssessmentRepository resumeAssessmentRepository;

    public AuthConfigDto getPublicAuthConfig() {
        return AuthConfigDto.builder()
            .authEnabled(authProperties.isEnabled())
            .entraConfigured(authProperties.isEntraConfigured())
            .localEnabled(authProperties.isLocalEnabled())
            .authority(authProperties.resolveAuthority())
            .clientId(authProperties.getClientId() != null ? authProperties.getClientId().trim() : "")
            .apiScope(authProperties.resolveFullApiScope())
            .build();
    }

    public boolean isAdminJwt(Jwt jwt) {
        if (jwt == null) {
            return false;
        }
        String adminRoleName = authProperties.getAdminRoleName() != null
            ? authProperties.getAdminRoleName().trim() : "Admin";

        Object rolesObj = jwt.getClaims().get("roles");
        if (rolesObj instanceof Collection<?> roles) {
            for (Object role : roles) {
                if (role != null && role.toString().trim().equalsIgnoreCase(adminRoleName)) {
                    return true;
                }
            }
        } else if (rolesObj instanceof String roleStr && roleStr.trim().equalsIgnoreCase(adminRoleName)) {
            return true;
        }

        // Local emails are typed in by the user and not verified, so they never grant admin rights
        if (LocalAuthService.ISSUER.equals(jwt.getClaimAsString("iss"))) {
            return false;
        }

        String email = extractEmail(jwt);
        if (email != null && authProperties.getAdminEmails() != null) {
            for (String configured : authProperties.getAdminEmails()) {
                if (configured == null) {
                    continue;
                }
                for (String token : configured.split(",")) {
                    if (!token.isBlank() && token.trim().equalsIgnoreCase(email)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Transactional
    public UserAccount syncUserFromJwt(Jwt jwt) {
        String subject = extractSubject(jwt);
        String email = extractEmail(jwt);
        String displayName = extractDisplayName(jwt, email);
        String role = isAdminJwt(jwt) ? "ADMIN" : "USER";

        UserAccount user = userAccountRepository.findByEntraSubject(subject)
            .orElseGet(() -> UserAccount.builder().entraSubject(subject).build());

        if (email != null && !email.isBlank()) {
            user.setEmail(email);
        }
        if (displayName != null && !displayName.isBlank()) {
            user.setDisplayName(displayName);
        }
        user.setRole(role);
        user.setLastLoginAt(LocalDateTime.now());
        return userAccountRepository.save(user);
    }

    @Transactional
    public Optional<UserAccount> syncAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            return Optional.of(syncUserFromJwt(jwtAuth.getToken()));
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(syncUserFromJwt(jwt));
        }
        return Optional.empty();
    }

    @Transactional
    public UserProfileDto getOrSyncProfile(Jwt jwt) {
        UserAccount user = syncUserFromJwt(jwt);
        return UserProfileDto.builder()
            .id(user.getId())
            .subject(user.getEntraSubject())
            .email(user.getEmail())
            .displayName(user.getDisplayName())
            .role(user.getRole())
            .admin("ADMIN".equalsIgnoreCase(user.getRole()))
            .lastLoginAt(user.getLastLoginAt())
            .build();
    }

    @Transactional(readOnly = true)
    public List<AssessmentHistoryDto> getMyAssessments(Jwt jwt) {
        String subject = extractSubject(jwt);
        return userAccountRepository.findByEntraSubject(subject)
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

    public static String extractSubject(Jwt jwt) {
        String oid = jwt.getClaimAsString("oid");
        if (oid != null && !oid.isBlank()) {
            return oid.trim();
        }
        return jwt.getSubject();
    }

    public static String extractEmail(Jwt jwt) {
        for (String claimName : List.of("email", "preferred_username", "upn")) {
            String value = jwt.getClaimAsString(claimName);
            if (value != null && !value.isBlank() && value.contains("@")) {
                return value.trim();
            }
        }
        Object emailsObj = jwt.getClaims().get("emails");
        if (emailsObj instanceof Collection<?> emails) {
            for (Object entry : emails) {
                if (entry != null && !entry.toString().isBlank()) {
                    return entry.toString().trim();
                }
            }
        }
        return null;
    }

    public static String extractDisplayName(Jwt jwt, String email) {
        String name = jwt.getClaimAsString("name");
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        String given = jwt.getClaimAsString("given_name");
        String family = jwt.getClaimAsString("family_name");
        String combined = ((given != null ? given.trim() : "") + " " + (family != null ? family.trim() : "")).trim();
        if (!combined.isBlank()) {
            return combined;
        }
        if (email != null && email.contains("@")) {
            return email.substring(0, email.indexOf('@'));
        }
        return "TechCounsel Member";
    }
}
