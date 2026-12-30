package com.ats;

import com.ats.auth.repository.UserAccountRepository;
import com.ats.enrollment.PremiumService;
import com.ats.enrollment.PremiumServiceRepository;
import com.ats.payments.PaymentRepository;
import com.ats.payments.PurchaseOrderRepository;
import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import com.ats.resumes.entity.ResumeAssessment;
import com.ats.resumes.entity.ResumeFile;
import com.ats.resumes.repository.ResumeAssessmentRepository;
import com.ats.resumes.repository.ResumeFileRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Walks through the real API: accounts, payment, the five steps, premium access, leads and private reports. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:platform_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
    "app.auth.enabled=true",
    "app.auth.admin-emails=boss@example.com",
    "app.auth.local-enabled=true",
    "app.auth.local-jwt-secret=test-secret-that-is-at-least-32-characters",
    "app.auth.local-admin-email=admin@example.com",
    "app.auth.local-admin-password=admin-password-1",
    "app.payments.provider=TEST",
    "app.payments.webhook-secret=" + PlatformFlowTest.SECRET,
    "app.rate-limit.enabled=false"
})
class PlatformFlowTest {

    static final String SECRET = "test-webhook-secret";
    private static final String[] STEPS =
        {"RESUME_PREPARATION", "PROFILE_UPGRADATION", "STUDY_MATERIAL", "MOCK_INTERVIEW_1", "MOCK_INTERVIEW_2"};

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ProgramRepository programs;
    @Autowired private PremiumServiceRepository premium;
    @Autowired private PurchaseOrderRepository orders;
    @Autowired private PaymentRepository payments;
    @Autowired private UserAccountRepository users;
    @Autowired private ResumeAssessmentRepository assessments;
    @Autowired private ResumeFileRepository resumeFiles;
    @MockitoBean private VectorStore vectorStore;

    private Program program;
    private String student;
    private String admin;

    private record Reply(int status, JsonNode data, String raw) {
    }

    @BeforeEach
    void setUp() throws Exception {
        program = programs.save(Program.builder().title("Test Program").category("JOB_SWITCH").description("d")
            .price(new BigDecimal("4999.00")).currency("INR").durationInWeeks(8).deliverables("[]").faqs("[]")
            .directEnrollmentEnabled(true).published(true).build());
        if (premium.findByCode("LIVE").isEmpty()) {
            premium.save(PremiumService.builder().code("LIVE").title("Live practice").description("d")
                .content("secret paid content").price(new BigDecimal("999.00")).currency("INR").published(true).build());
        }
        student = register("student-" + UUID.randomUUID() + "@example.com");
        admin = login("admin@example.com", "admin-password-1");
    }

    @Test
    void registeringNeverGivesAdminRightsEvenWithAnAdminEmail() throws Exception {
        String token = register("boss@example.com");
        assertEquals(403, call(get("/api/v1/admin/leads"), token, null).status());
        assertFalse(call(get("/api/v1/auth/me"), token, null).data().get("admin").asBoolean());
        assertEquals(200, call(get("/api/v1/admin/leads"), admin, null).status());
        assertEquals(401, call(get("/api/v1/admin/leads"), null, null).status());
        assertEquals(401, call(get("/api/v1/admin/leads"), admin + "x", null).status());
    }

    @Test
    void everyAdminAddressRefusesStudents() throws Exception {
        for (String path : new String[]{"leads", "leads/export", "leads/1", "enrollments", "orders", "reports", "audit",
            "mentors", "premium-services", "notifications", "privacy-requests", "programs"}) {
            assertEquals(403, call(get("/api/v1/admin/" + path), student, null).status(), path);
            assertEquals(401, call(get("/api/v1/admin/" + path), null, null).status(), path);
        }
        assertEquals(403, call(post("/api/v1/admin/enrollments"), student, Map.of()).status());
    }

    @Test
    void wrongPasswordAndDuplicateEmailAreRefused() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@example.com";
        register(email);
        Map<String, String> again = Map.of("name", "A", "email", email.toUpperCase(), "password", "long-password-1");
        assertEquals(409, call(post("/api/v1/auth/register"), null, again).status());
        for (int i = 0; i < 8; i++) {
            assertEquals(401, call(post("/api/v1/auth/login"), null, Map.of("email", email, "password", "nope")).status());
        }
        assertEquals(429, call(post("/api/v1/auth/login"), null,
            Map.of("email", email, "password", "long-password-1")).status());
        assertEquals(400, call(post("/api/v1/auth/register"), null,
            Map.of("name", "A", "email", "short@example.com", "password", "short")).status());
    }

    @Test
    void failedAndCancelledPaymentsUnlockNothingAndRetryWorks() throws Exception {
        for (String outcome : new String[]{"FAILED", "CANCELLED"}) {
            String ref = order(student).data().get("ref").asText();
            assertEquals(outcome, finish(ref, outcome, student).data().get("status").asText());
            assertEquals(0, dashboard(student).size());
        }
        assertEquals("PAID", finish(order(student).data().get("ref").asText(), "PAID", student).data().get("status").asText());
        assertEquals(1, dashboard(student).size());
        assertEquals(409, order(student).status());
    }

    @Test
    void anOpenOrderIsReusedAndPriceComesFromTheServer() throws Exception {
        Reply first = order(student);
        assertEquals(499900, first.data().get("amountMinor").asLong());
        assertEquals(first.data().get("ref"), order(student).data().get("ref"));
        program.setPrice(new BigDecimal("5999.00"));
        programs.save(program);
        Reply fresh = order(student);
        assertNotEquals(first.data().get("ref"), fresh.data().get("ref"));
        assertEquals(599900, fresh.data().get("amountMinor").asLong());
        assertEquals(400, call(post("/api/v1/orders"), student,
            Map.of("programId", program.getId(), "termsAccepted", false)).status());
        assertEquals(401, call(post("/api/v1/orders"), null,
            Map.of("programId", program.getId(), "termsAccepted", true)).status());
    }

    @Test
    void webhookNeedsAValidSignatureTheRightAmountAndIgnoresRepeats() throws Exception {
        String ref = order(student).data().get("ref").asText();
        String providerId = orders.findByPublicRef(ref).orElseThrow().getProviderOrderId();
        String eventId = UUID.randomUUID().toString();
        String good = event(eventId, providerId, 499900);

        assertEquals(401, webhook(good, "bad"));
        assertEquals(401, webhook(good, null));
        assertEquals(0, dashboard(student).size());

        String cheap = event(UUID.randomUUID().toString(), providerId, 100);
        assertEquals(200, webhook(cheap, sign(cheap)));
        assertEquals(0, dashboard(student).size());

        long before = payments.count();
        assertEquals(200, webhook(good, sign(good)));
        assertEquals(200, webhook(good, sign(good)));
        assertEquals(before + 1, payments.count());
        assertEquals(1, dashboard(student).size());

        String late = event(UUID.randomUUID().toString(), providerId, 499900).replace("PAID", "FAILED");
        assertEquals(200, webhook(late, sign(late)));
        assertEquals("PAID", call(get("/api/v1/orders/" + ref + "/status"), student, null).data().get("status").asText());
    }

    @Test
    void ordersAndEnrollmentsArePrivateToTheirOwner() throws Exception {
        String ref = order(student).data().get("ref").asText();
        String other = register("other-" + UUID.randomUUID() + "@example.com");
        assertEquals(404, call(get("/api/v1/orders/" + ref + "/status"), other, null).status());
        assertEquals(404, finish(ref, "PAID", other).status());
        finish(ref, "PAID", student);
        long id = dashboard(student).get(0).get("id").asLong();
        assertEquals(404, call(get("/api/v1/enrollments/" + id + "/milestones"), other, null).status());
        assertEquals(404, call(patch("/api/v1/mentor/enrollments/" + id + "/milestones/RESUME_PREPARATION"), other,
            Map.of("status", "COMPLETED")).status());
        assertEquals(404, call(patch("/api/v1/mentor/enrollments/" + id + "/milestones/RESUME_PREPARATION"), student,
            Map.of("status", "COMPLETED")).status());
    }

    @Test
    void fiveStepsMustBeDoneInOrderAndOnlyByStaff() throws Exception {
        long id = enroll(student);
        JsonNode steps = dashboard(student).get(0).get("steps");
        assertEquals(5, steps.size());
        for (int i = 0; i < 5; i++) {
            assertEquals(STEPS[i], steps.get(i).get("code").asText());
            assertEquals(i == 0, steps.get(i).get("actionable").asBoolean());
        }
        assertEquals(409, step(id, STEPS[1], Map.of("status", "COMPLETED")).status());
        assertEquals(409, submit(id, STEPS[1], "early").status());
        JsonNode sent = submit(id, STEPS[0], "my resume").data().get("steps").get(0);
        assertEquals("IN_PROGRESS", sent.get("status").asText());

        for (int i = 0; i < 3; i++) {
            assertEquals((i + 1) * 20, step(id, STEPS[i], Map.of("status", "COMPLETED")).data().get("progressPercent").asInt());
        }
        assertEquals(409, submit(id, STEPS[0], "again").status());
        assertEquals(400, step(id, STEPS[3], Map.of("status", "COMPLETED")).status());
        assertEquals(60, dashboard(student).get(0).get("progressPercent").asInt());
        step(id, STEPS[3], Map.of("status", "COMPLETED", "feedback", "Good"));
        assertEquals(409, step(id, STEPS[0], Map.of("status", "IN_PROGRESS")).status());
        Reply last = step(id, STEPS[4], Map.of("status", "COMPLETED", "feedback", "Ready"));
        assertEquals(100, last.data().get("progressPercent").asInt());
        assertEquals("admin@example.com", last.data().get("steps").get(4).get("completedBy").asText());
    }

    @Test
    void onlyTheAssignedMentorSeesAndUpdatesTheStudent() throws Exception {
        long id = enroll(student);
        String email = "mentor-" + UUID.randomUUID() + "@example.com";
        String mentor = register(email);
        assertEquals(0, call(get("/api/v1/mentor/enrollments"), mentor, null).data().size());
        assertEquals(200, call(put("/api/v1/admin/enrollments/" + id + "/mentor"), admin, Map.of("email", email)).status());
        assertEquals(1, call(get("/api/v1/mentor/enrollments"), mentor, null).data().size());
        assertEquals(200, call(patch("/api/v1/mentor/enrollments/" + id + "/milestones/RESUME_PREPARATION"), mentor,
            Map.of("status", "COMPLETED")).status());
        assertEquals(403, call(get("/api/v1/admin/enrollments"), mentor, null).status());
        assertEquals(400, call(put("/api/v1/admin/enrollments/" + id + "/mentor"), admin,
            Map.of("email", "nobody@example.com")).status());
    }

    @Test
    void premiumContentStaysClosedUntilPaidAndDoesNotChangeProgress() throws Exception {
        long id = enroll(student);
        String path = "/api/v1/enrollments/" + id + "/premium/LIVE";
        assertEquals(403, call(get(path), student, null).status());
        assertFalse(call(get("/api/v1/student/dashboard"), student, null).raw().contains("secret paid content"));
        assertFalse(call(get("/api/v1/premium-services"), null, null).raw().contains("secret paid content"));
        Reply order = call(post("/api/v1/premium-purchases"), student,
            Map.of("enrollmentId", id, "serviceCode", "LIVE", "termsAccepted", true));
        assertEquals(201, order.status());
        String ref = order.data().get("ref").asText();
        finish(ref, "FAILED", student);
        assertEquals(403, call(get(path), student, null).status());
        ref = call(post("/api/v1/premium-purchases"), student,
            Map.of("enrollmentId", id, "serviceCode", "LIVE", "termsAccepted", true)).data().get("ref").asText();
        finish(ref, "PAID", student);
        assertEquals("secret paid content", call(get(path), student, null).data().get("content").asText());
        JsonNode mine = dashboard(student).get(0);
        assertEquals(0, mine.get("progressPercent").asInt());
        assertEquals(5, mine.get("steps").size());
    }

    @Test
    void leadsNeedConsentAndMoveThroughTheTeamList() throws Exception {
        Map<String, Object> noConsent = Map.of("name", "=HYPERLINK(1)", "email", "lead@example.com",
            "careerGoal", "First job", "preferredMethod", "EMAIL");
        assertEquals(400, call(post("/api/v1/leads"), null, noConsent).status());
        Map<String, Object> ok = new java.util.HashMap<>(noConsent);
        ok.put("contactConsent", true);
        ok.put("source", "PROGRAM_PAGE");
        ok.put("programId", program.getId());
        long id = call(post("/api/v1/leads"), null, ok).data().get("id").asLong();
        String path = "/api/v1/admin/leads/" + id;
        JsonNode lead = call(get(path), admin, null).data();
        assertEquals("NEW", lead.get("status").asText());
        assertEquals("PROGRAM_PAGE", lead.get("source").asText());
        assertFalse(lead.get("marketingConsent").asBoolean());

        assertEquals(400, call(patch(path), admin, Map.of("status", "CLOSED")).status());
        assertEquals(400, call(patch(path), admin, Map.of("status", "COUNSELLING_SCHEDULED")).status());
        JsonNode moved = call(patch(path), admin, Map.of("status", "COUNSELLING_SCHEDULED",
            "counsellingAt", "2027-01-10T10:00:00", "assignedTo", "Asha", "note", "Call in the morning")).data();
        assertEquals("COUNSELLING_SCHEDULED", moved.get("status").asText());
        assertTrue(moved.get("activities").size() >= 4);
        assertEquals("admin@example.com", moved.get("activities").get(0).get("actor").asText());

        assertEquals(1, call(get("/api/v1/admin/leads").param("programId", "" + program.getId())
            .param("assignedTo", "asha").param("status", "COUNSELLING_SCHEDULED"), admin, null).data().get("total").asInt());
        assertEquals(0, call(get("/api/v1/admin/leads").param("q", "100%"), admin, null).data().get("total").asInt());
        assertTrue(call(get("/api/v1/admin/leads/export"), admin, null).raw().contains("\"'=HYPERLINK(1)\""));
    }

    @Test
    void reportsOpenOnlyByPrivateLinkAndOnlyForTheirOwner() throws Exception {
        call(get("/api/v1/auth/me"), student, null);
        long studentId = call(get("/api/v1/auth/me"), student, null).data().get("id").asLong();
        ResumeAssessment anonymous = assessments.save(ResumeAssessment.builder().resumeFile(resume()).targetRole("Java Developer").overallScore(70).structureScore(10).skillsScore(10).experienceScore(10).projectsScore(10).alignmentScore(10).completenessScore(5).feedbackJson("{}").build());
        ResumeAssessment owned = assessments.save(ResumeAssessment.builder().resumeFile(resume()).targetRole("Java Developer").overallScore(70).structureScore(10).skillsScore(10).experienceScore(10).projectsScore(10).alignmentScore(10).completenessScore(5).feedbackJson("{}")
            .user(users.findById(studentId).orElseThrow()).build());
        String base = "/api/v1/resume-assessments/";
        String other = register("reader-" + UUID.randomUUID() + "@example.com");

        assertEquals(200, call(get(base + anonymous.getPublicToken()), null, null).status());
        assertTrue(call(get(base + anonymous.getId()), null, null).status() >= 400);
        assertEquals(404, call(get(base + UUID.randomUUID()), null, null).status());
        assertEquals(404, call(get(base + owned.getPublicToken()), null, null).status());
        assertEquals(404, call(get(base + owned.getPublicToken()), other, null).status());
        assertEquals(404, call(delete(base + owned.getPublicToken()), other, null).status());
        assertEquals(200, call(get(base + owned.getPublicToken()), student, null).status());
        assertEquals(200, call(get(base + owned.getPublicToken()), admin, null).status());
        long files = resumeFiles.count();
        assertEquals(200, call(delete(base + owned.getPublicToken()), student, null).status());
        assertEquals(files - 1, resumeFiles.count());
        assertEquals(404, call(get(base + owned.getPublicToken()), student, null).status());
    }

    @Test
    void adminCanEnrollByHandAndReportsSeparateTestMoney() throws Exception {
        String email = call(get("/api/v1/auth/me"), student, null).data().get("email").asText();
        Map<String, Object> body = Map.of("email", email, "programId", program.getId(), "note", "Bank transfer 123");
        assertEquals(201, call(post("/api/v1/admin/enrollments"), admin, body).status());
        assertEquals(409, call(post("/api/v1/admin/enrollments"), admin, body).status());
        assertEquals(1, dashboard(student).size());
        assertEquals(409, call(delete("/api/v1/admin/programs/" + program.getId()), admin, null).status());
        Reply report = call(get("/api/v1/admin/reports"), admin, null);
        assertEquals(200, report.status());
        assertTrue(report.raw().contains("MANUAL"));
        assertTrue(call(get("/api/v1/admin/audit"), admin, null).raw().contains("PAYMENT_CONFIRMED_BY_HAND"));
    }

    @Test
    void privacyRequestsReachTheTeamAndMentorsStartHidden() throws Exception {
        assertEquals(201, call(post("/api/v1/privacy/requests"), null,
            Map.of("email", "me@example.com", "type", "DELETE")).status());
        JsonNode list = call(get("/api/v1/admin/privacy-requests"), admin, null).data();
        assertEquals("OPEN", list.get(0).get("status").asText());
        assertEquals("DONE", call(post("/api/v1/admin/privacy-requests/" + list.get(0).get("id").asLong() + "/done"),
            admin, null).data().get("status").asText());

        call(post("/api/v1/admin/mentors"), admin, Map.of("name", "Hidden One", "jobTitle", "Engineer"));
        assertFalse(call(get("/api/v1/mentors"), null, null).raw().contains("Hidden One"));
        assertEquals(400, call(post("/api/v1/admin/mentors"), admin,
            Map.of("name", "X", "jobTitle", "Y", "linkedinUrl", "javascript:alert(1)")).status());
    }

    // Helpers

    private ResumeFile resume() {
        return resumeFiles.save(ResumeFile.builder().fileName("cv.pdf").fileType("application/pdf").fileSize(10L)
            .textContent("Java developer").build());
    }

    private Reply call(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        var response = mvc.perform(request).andReturn().getResponse();
        String raw = response.getContentAsString(StandardCharsets.UTF_8);
        return new Reply(response.getStatus(), raw.startsWith("{") ? json.readTree(raw).get("data") : null, raw);
    }

    private String register(String email) throws Exception {
        Reply reply = call(post("/api/v1/auth/register"), null,
            Map.of("name", "Test Person", "email", email, "password", "long-password-1"));
        return reply.status() == 409 ? login(email, "long-password-1") : reply.data().get("token").asText();
    }

    private String login(String email, String password) throws Exception {
        return call(post("/api/v1/auth/login"), null, Map.of("email", email, "password", password)).data().get("token").asText();
    }

    private Reply order(String token) throws Exception {
        return call(post("/api/v1/orders"), token, Map.of("programId", program.getId(), "termsAccepted", true));
    }

    private Reply finish(String ref, String outcome, String token) throws Exception {
        return call(post("/api/v1/payments/test/" + ref).param("outcome", outcome), token, null);
    }

    private JsonNode dashboard(String token) throws Exception {
        return call(get("/api/v1/student/dashboard"), token, null).data().get("enrollments");
    }

    private long enroll(String token) throws Exception {
        finish(order(token).data().get("ref").asText(), "PAID", token);
        return dashboard(token).get(0).get("id").asLong();
    }

    private Reply step(long id, String code, Map<String, String> body) throws Exception {
        return call(patch("/api/v1/admin/enrollments/" + id + "/milestones/" + code), admin, body);
    }

    private Reply submit(long id, String code, String note) throws Exception {
        return call(post("/api/v1/enrollments/" + id + "/milestones/" + code + "/submit"), student, Map.of("note", note));
    }

    private String event(String eventId, String providerOrderId, long amount) throws Exception {
        return json.writeValueAsString(Map.of("eventId", eventId, "providerOrderId", providerOrderId,
            "providerPaymentId", "p", "status", "PAID", "amountMinor", amount, "currency", "INR"));
    }

    private int webhook(String body, String signature) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/payments/webhook")
            .contentType(MediaType.APPLICATION_JSON).content(body);
        if (signature != null) {
            request.header("X-Payment-Signature", signature);
        }
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private static String sign(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }
}
