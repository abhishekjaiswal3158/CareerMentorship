package com.ats.payments;

import com.ats.auth.service.CurrentUserService;
import com.ats.payments.PaymentService.OrderView;
import com.ats.payments.PurchaseOrder.Status;
import com.ats.programs.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Plays the part of the payment company by sending the same signed notification it would. Test mode only. */
@RestController
@ConditionalOnProperty(name = "app.payments.provider", havingValue = "TEST")
@RequiredArgsConstructor
public class TestPaymentController {

    private final PaymentService service;
    private final TestPaymentGateway gateway;
    private final CurrentUserService currentUser;

    @PostMapping("/api/v1/payments/test/{ref}")
    public ApiResponse<OrderView> finish(@PathVariable String ref, @RequestParam Status outcome, Authentication auth) {
        PurchaseOrder order = service.requireOwn(ref, currentUser.require(auth));
        String body = gateway.toBody(new PaymentGateway.Event("test_event_" + UUID.randomUUID(), order.getProviderOrderId(),
            "test_payment_" + UUID.randomUUID(), outcome, order.getAmountMinor(), order.getCurrency()));
        service.handleNotification(body, gateway.sign(body));
        return ApiResponse.success(service.own(ref, currentUser.require(auth)));
    }
}
