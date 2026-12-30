package com.ats.enrollment;

import com.ats.auth.entity.UserAccount;
import com.ats.auth.service.CurrentUserService;
import com.ats.common.exception.ApiException;
import com.ats.audit.AuditService;
import com.ats.notifications.Notification;
import com.ats.notifications.NotificationService;
import com.ats.programs.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class EnrollmentController {

    private static final String LINK = "^(https?://.*)?$";

    private final EnrollmentService service;
    private final PremiumServiceRepository premiumServices;
    private final NotificationService notifications;
    private final CurrentUserService currentUser;
    private final AuditService audit;

    public record SubmitRequest(
        @Size(max = 4000, message = "The note is too long") String note,
        @Size(max = 500) @Pattern(regexp = LINK, message = "The link must start with http:// or https://") String link) {
    }

    public record StepUpdateRequest(
        Milestone.Status status, @Size(max = 8000) String feedback, LocalDateTime sessionAt,
        @Size(max = 500) @Pattern(regexp = LINK, message = "The link must start with http:// or https://") String meetingLink) {
    }

    public record MentorRequest(@Size(max = 200) String email) {
    }

    public record PremiumRequest(
        @NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 4000) String description,
        @NotBlank @Size(max = 8000) String content,
        @NotNull @DecimalMin(value = "1.00", message = "Set a price of at least 1") BigDecimal price,
        @Min(1) Integer accessDays, boolean published) {
    }

    @GetMapping("/student/dashboard")
    public ApiResponse<Map<String, Object>> dashboard(Authentication auth) {
        UserAccount user = currentUser.require(auth);
        List<Notification> notices = notifications.forUser(user.getId());
        return ApiResponse.success(Map.of("name", user.getDisplayName(), "enrollments", service.forStudent(user),
            "notifications", notices));
    }

    @PostMapping("/student/notifications/read")
    public ApiResponse<Void> readNotifications(Authentication auth) {
        notifications.markRead(currentUser.require(auth).getId());
        return ApiResponse.success(null);
    }

    @GetMapping("/enrollments/{id}/milestones")
    public ApiResponse<EnrollmentViews.Detail> own(@PathVariable Long id, Authentication auth) {
        return ApiResponse.success(service.own(id, currentUser.require(auth)));
    }

    @PostMapping("/enrollments/{id}/milestones/{code}/submit")
    public ApiResponse<EnrollmentViews.Detail> submit(@PathVariable Long id, @PathVariable MilestoneCode code,
                                                      @Valid @RequestBody SubmitRequest request, Authentication auth) {
        return ApiResponse.success(
            service.studentSubmit(id, code, request.note(), request.link(), currentUser.require(auth)));
    }

    @GetMapping("/premium-services")
    public ApiResponse<List<PremiumService>> premium() {
        return ApiResponse.success(premiumServices.findByPublishedTrueOrderById());
    }

    @GetMapping("/enrollments/{id}/premium/{code}")
    public ApiResponse<Map<String, String>> premiumContent(@PathVariable Long id, @PathVariable String code, Authentication auth) {
        return ApiResponse.success(Map.of("content", service.premiumContent(id, code, currentUser.require(auth))));
    }

    @GetMapping("/mentor/enrollments")
    public ApiResponse<List<EnrollmentViews.Detail>> mentorList(Authentication auth) {
        return ApiResponse.success(service.forMentor(currentUser.require(auth)));
    }

    @PatchMapping({"/mentor/enrollments/{id}/milestones/{code}", "/admin/enrollments/{id}/milestones/{code}"})
    public ApiResponse<EnrollmentViews.Detail> updateStep(@PathVariable Long id, @PathVariable MilestoneCode code,
                                                          @Valid @RequestBody StepUpdateRequest r, Authentication auth) {
        return ApiResponse.success(service.staffUpdate(id, code,
            new EnrollmentService.StaffUpdate(r.status(), r.feedback(), r.sessionAt(), r.meetingLink()),
            currentUser.require(auth)));
    }

    @GetMapping("/admin/enrollments")
    public ApiResponse<List<EnrollmentViews.Detail>> adminList() {
        return ApiResponse.success(service.forAdmin());
    }

    @PutMapping("/admin/enrollments/{id}/mentor")
    public ApiResponse<EnrollmentViews.Detail> assignMentor(@PathVariable Long id, @Valid @RequestBody MentorRequest request,
                                                            Authentication auth) {
        return ApiResponse.success(
            service.assignMentor(id, request.email(), CurrentUserService.label(currentUser.require(auth))));
    }

    @GetMapping("/admin/premium-services")
    public ApiResponse<List<Map<String, Object>>> adminPremium() {
        return ApiResponse.success(premiumServices.findAll().stream()
            .map(p -> Map.<String, Object>of("service", p, "content", p.getContent())).toList());
    }

    @PutMapping("/admin/premium-services/{code}")
    public ApiResponse<PremiumService> updatePremium(@PathVariable String code, @Valid @RequestBody PremiumRequest r,
                                                     Authentication auth) {
        PremiumService p = premiumServices.findByCode(code)
            .orElseThrow(() -> ApiException.notFound("This service was not found."));
        p.setTitle(r.title());
        p.setDescription(r.description());
        p.setContent(r.content());
        p.setPrice(r.price());
        p.setAccessDays(r.accessDays());
        p.setPublished(r.published());
        audit.record(CurrentUserService.label(currentUser.require(auth)), "PREMIUM_UPDATED", "PREMIUM_SERVICE", code,
            "price " + r.price() + ", published " + r.published());
        return ApiResponse.success(premiumServices.save(p));
    }

    @GetMapping("/admin/notifications")
    public ApiResponse<List<Notification>> teamNotifications() {
        return ApiResponse.success(notifications.forTeam());
    }

    @PostMapping("/admin/notifications/read")
    public ApiResponse<Void> readTeamNotifications() {
        notifications.markRead(null);
        return ApiResponse.success(null);
    }
}
