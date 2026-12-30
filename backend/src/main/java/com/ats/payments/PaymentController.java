package com.ats.payments;

import com.ats.auth.service.CurrentUserService;
import com.ats.payments.PaymentService.OrderView;
import com.ats.programs.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService service;
    private final CurrentUserService currentUser;

    public record OrderRequest(@NotNull Long programId,
                               @AssertTrue(message = "Please accept the terms first") boolean termsAccepted) {
    }

    public record PremiumPurchaseRequest(@NotNull Long enrollmentId, @NotBlank String serviceCode,
                                         @AssertTrue(message = "Please accept the terms first") boolean termsAccepted) {
    }

    public record ManualEnrollmentRequest(@NotBlank @Email String email, @NotNull Long programId,
                                          @NotBlank(message = "Write how the payment was confirmed") @Size(max = 1000) String note) {
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderView> orderProgram(@Valid @RequestBody OrderRequest request, Authentication auth) {
        return ApiResponse.success(service.orderProgram(request.programId(), currentUser.require(auth)));
    }

    @PostMapping("/premium-purchases")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderView> orderPremium(@Valid @RequestBody PremiumPurchaseRequest request, Authentication auth) {
        return ApiResponse.success(
            service.orderPremium(request.enrollmentId(), request.serviceCode(), currentUser.require(auth)));
    }

    @GetMapping("/orders/{ref}/status")
    public ApiResponse<OrderView> status(@PathVariable String ref, Authentication auth) {
        return ApiResponse.success(service.own(ref, currentUser.require(auth)));
    }

    @PostMapping("/payments/webhook")
    public ApiResponse<Void> webhook(@RequestBody String body,
                                     @RequestHeader(value = "X-Payment-Signature", required = false) String signature) {
        service.handleNotification(body, signature);
        return ApiResponse.success(null);
    }

    @GetMapping("/admin/orders")
    public ApiResponse<List<OrderView>> history() {
        return ApiResponse.success(service.history());
    }

    @PostMapping("/admin/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderView> enrollByAdmin(@Valid @RequestBody ManualEnrollmentRequest r, Authentication auth) {
        return ApiResponse.success(service.enrollByAdmin(r.email(), r.programId(), r.note(),
            CurrentUserService.label(currentUser.require(auth))));
    }
}
