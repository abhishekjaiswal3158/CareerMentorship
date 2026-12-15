package com.ats.auth;

import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.config.SecurityConfig;
import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import com.ats.resumes.entity.ResumeAssessment;
import com.ats.resumes.repository.ResumeAssessmentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "app.auth.enabled=true",
    "app.auth.tenant-id=test-tenant-id",
    "app.auth.subdomain=techcounsel-test",
    "app.auth.client-id=test-client-id",
    "app.auth.admin-emails=lead-admin@techcounsel.com",
    "app.auth.admin-role-name=Admin"
})
class SecurityAndAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ResumeAssessmentRepository resumeAssessmentRepository;

    @Autowired
    private ProgramRepository programRepository;

    @MockitoBean
    private VectorStore vectorStore;

    @TestConfiguration
    static class TestJwtDecoderConfig {
        @Bean
        @Primary
        JwtDecoder testJwtDecoder() {
            return token -> switch (token) {
                case "consumer-google-token" -> Jwt.withTokenValue(token)
                    .header("alg", "RS256")
                    .subject("sub-google-123")
                    .claim("oid", "oid-google-123")
                    .claim("emails", List.of("candidate@gmail.com"))
                    .claim("name", "Priya Sharma")
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(3600))
                    .build();
                case "consumer-history-token" -> Jwt.withTokenValue(token)
                    .header("alg", "RS256")
                    .subject("sub-history-456")
                    .claim("oid", "oid-history-456")
                    .claim("email", "history@gmail.com")
                    .claim("name", "Ankit Kumar")
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(3600))
                    .build();
                case "admin-role-token" -> Jwt.withTokenValue(token)
                    .header("alg", "RS256")
                    .subject("sub-admin-role-1")
                    .claim("oid", "oid-admin-role-1")
                    .claim("email", "ops@techcounsel.com")
                    .claim("name", "Ops Manager")
                    .claim("roles", List.of("Admin"))
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(3600))
                    .build();
                case "admin-email-token" -> Jwt.withTokenValue(token)
                    .header("alg", "RS256")
                    .subject("sub-admin-email-2")
                    .claim("oid", "oid-admin-email-2")
                    .claim("email", "lead-admin@techcounsel.com")
                    .claim("name", "Lead Admin")
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(3600))
                    .build();
                default -> throw new BadJwtException("Invalid test token");
            };
        }
    }

    @Test
    void publicEndpoints_remainAccessibleWithoutLogin() throws Exception {
        mockMvc.perform(get("/api/v1/auth/config"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.authEnabled", is(true)))
            .andExpect(jsonPath("$.data.entraConfigured", is(true)))
            .andExpect(jsonPath("$.data.authority", is("https://techcounsel-test.ciamlogin.com/test-tenant-id")))
            .andExpect(jsonPath("$.data.clientId", is("test-client-id")))
            .andExpect(jsonPath("$.data.apiScope", is("api://test-client-id/access_as_user")));

        mockMvc.perform(get("/api/v1/programs"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/resume-assessments/ai-status"))
            .andExpect(status().isOk());
    }

    @Test
    void protectedEndpoints_rejectAnonymousWith401Json() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.success", is(false)));

        mockMvc.perform(get("/api/v1/auth/my-assessments"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/programs"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void consumerGoogleLogin_syncsUserProfileAndBlocksAdminRoutesWith403() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer consumer-google-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.subject", is("oid-google-123")))
            .andExpect(jsonPath("$.data.email", is("candidate@gmail.com")))
            .andExpect(jsonPath("$.data.displayName", is("Priya Sharma")))
            .andExpect(jsonPath("$.data.role", is("USER")))
            .andExpect(jsonPath("$.data.admin", is(false)));

        // Non-admin MSAL user gets 403 on admin endpoints
        mockMvc.perform(get("/api/v1/admin/programs")
                .header("Authorization", "Bearer consumer-google-token"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.success", is(false)));
    }

    @Test
    void myAssessments_returnsOnlySignedInUsersSavedHistory() throws Exception {
        UserAccount owner = userAccountRepository.save(UserAccount.builder()
            .entraSubject("oid-history-456")
            .email("history@gmail.com")
            .displayName("Ankit Kumar")
            .role("USER")
            .build());

        Program program = programRepository.save(Program.builder()
            .title("Job Switch Track")
            .category("JOB_SWITCH")
            .description("Switch faster")
            .price(new BigDecimal("9999"))
            .currency("INR")
            .durationInWeeks(8)
            .published(true)
            .directEnrollmentEnabled(true)
            .build());

        resumeAssessmentRepository.save(ResumeAssessment.builder()
            .targetRole("Backend Engineer")
            .overallScore(82)
            .structureScore(18)
            .skillsScore(21)
            .experienceScore(16)
            .projectsScore(12)
            .alignmentScore(11)
            .completenessScore(4)
            .feedbackJson("{}")
            .recommendedProgram(program)
            .user(owner)
            .build());

        mockMvc.perform(get("/api/v1/auth/my-assessments")
                .header("Authorization", "Bearer consumer-history-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
            .andExpect(jsonPath("$.data[0].targetRole", is("Backend Engineer")))
            .andExpect(jsonPath("$.data[0].overallScore", is(82)))
            .andExpect(jsonPath("$.data[0].passing", is(true)));
    }

    @Test
    void adminRoutes_allowEntraAppRoleAndConfiguredAdminEmailAllowlist() throws Exception {
        mockMvc.perform(get("/api/v1/admin/programs")
                .header("Authorization", "Bearer admin-role-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer admin-email-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.role", is("ADMIN")))
            .andExpect(jsonPath("$.data.admin", is(true)));

        mockMvc.perform(get("/api/v1/admin/programs")
                .header("Authorization", "Bearer admin-email-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    void tokenValidator_supportsCommonWorkforceAndCiamIssuers() {
        AuthProperties commonProps = new AuthProperties();
        commonProps.setEnabled(true);
        commonProps.setTenantId("common");
        commonProps.setSubdomain("");
        commonProps.setClientId("spa-client-id");

        SecurityConfig commonConfig = new SecurityConfig(commonProps, null, new ObjectMapper());
        OAuth2TokenValidator<Jwt> validator = commonConfig.buildTokenValidator();

        Jwt msaJwt = Jwt.withTokenValue("t1")
            .header("alg", "RS256")
            .issuer("https://login.microsoftonline.com/9188040d-6c67-4c5b-b112-36a304b66dad/v2.0")
            .claim("tid", "9188040d-6c67-4c5b-b112-36a304b66dad")
            .audience(List.of("api://spa-client-id"))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();

        assertFalse(validator.validate(msaJwt).hasErrors());

        Jwt wrongAudienceJwt = Jwt.withTokenValue("t2")
            .header("alg", "RS256")
            .issuer("https://login.microsoftonline.com/9188040d-6c67-4c5b-b112-36a304b66dad/v2.0")
            .claim("tid", "9188040d-6c67-4c5b-b112-36a304b66dad")
            .audience(List.of("different-client-id"))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();

        assertTrue(validator.validate(wrongAudienceJwt).hasErrors());
    }
}
