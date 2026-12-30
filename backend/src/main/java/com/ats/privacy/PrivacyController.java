package com.ats.privacy;

import com.ats.audit.AuditService;
import com.ats.auth.service.CurrentUserService;
import com.ats.common.exception.ApiException;
import com.ats.notifications.NotificationService;
import com.ats.programs.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PrivacyController {

    private final PrivacyRequestRepository requests;
    private final NotificationService notifications;
    private final CurrentUserService currentUser;
    private final AuditService audit;

    public record NewRequest(
        @NotBlank(message = "Enter your email") @Email(message = "Enter a valid email") @Size(max = 200) String email,
        @NotNull @Pattern(regexp = "DELETE|COPY", message = "Choose what you need") String type,
        @Size(max = 2000) String details) {
    }

    @PostMapping("/privacy/requests")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ApiResponse<Void> create(@Valid @RequestBody NewRequest r) {
        requests.save(PrivacyRequest.builder().email(r.email().trim()).type(r.type()).details(r.details()).build());
        notifications.notifyTeam("New privacy request", r.type().equals("DELETE") ? "Delete my data" : "Send me my data",
            "/admin/privacy");
        return ApiResponse.success("We have your request and will reply by email", null);
    }

    @GetMapping("/admin/privacy-requests")
    public ApiResponse<List<PrivacyRequest>> list() {
        return ApiResponse.success(requests.findTop200ByOrderByIdDesc());
    }

    @PostMapping("/admin/privacy-requests/{id}/done")
    @Transactional
    public ApiResponse<PrivacyRequest> done(@PathVariable Long id, Authentication auth) {
        PrivacyRequest request = requests.findById(id)
            .orElseThrow(() -> ApiException.notFound("This request was not found."));
        String actor = CurrentUserService.label(currentUser.require(auth));
        request.setStatus("DONE");
        request.setHandledBy(actor);
        request.setHandledAt(LocalDateTime.now());
        audit.record(actor, "PRIVACY_REQUEST_DONE", "PRIVACY_REQUEST", id, request.getType());
        return ApiResponse.success(requests.save(request));
    }
}
