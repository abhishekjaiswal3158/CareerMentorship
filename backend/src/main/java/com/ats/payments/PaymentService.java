package com.ats.payments;

import com.ats.audit.AuditService;
import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.auth.service.CurrentUserService;
import com.ats.common.exception.ApiException;
import com.ats.enrollment.*;
import com.ats.leads.service.LeadService;
import com.ats.notifications.NotificationService;
import com.ats.payments.PurchaseOrder.Status;
import com.ats.payments.PurchaseOrder.Type;
import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Orders and payments. Nothing is unlocked here until a signed provider notification or an admin confirms it. */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PurchaseOrderRepository orders;
    private final PaymentRepository payments;
    private final ProgramRepository programs;
    private final PremiumServiceRepository premiumServices;
    private final PremiumEntitlementRepository entitlements;
    private final EnrollmentRepository enrollments;
    private final EnrollmentService enrollmentService;
    private final UserAccountRepository users;
    private final LeadService leads;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ObjectProvider<PaymentGateway> gateways;

    public record OrderView(String ref, Long programId, String title, long amountMinor, String currency, String status,
                            String type, String provider, String checkoutUrl, LocalDateTime createdAt, String buyer, Long id) {
    }

    public boolean isOpen() {
        return gateways.getIfAvailable() != null;
    }

    @Transactional
    public OrderView orderProgram(Long programId, UserAccount user) {
        PaymentGateway gateway = requireGateway();
        Program program = programs.findByIdAndPublishedTrue(programId)
            .orElseThrow(() -> ApiException.notFound("This program is not available right now."));
        if (!program.isDirectEnrollmentEnabled()) {
            throw ApiException.conflict("Please request counselling before joining this program.");
        }
        if (enrollments.findByUserIdAndProgramId(user.getId(), programId).isPresent()) {
            throw ApiException.conflict("You are already enrolled in this program.");
        }
        leads.markPaymentPending(user, program);
        return order(gateway, user, Type.BASE_PROGRAM, program, null, null, program.getTitle(),
            program.getRefundTerms(), program.getPrice(), program.getCurrency());
    }

    @Transactional
    public OrderView orderPremium(Long enrollmentId, String code, UserAccount user) {
        PaymentGateway gateway = requireGateway();
        Enrollment enrollment = enrollmentService.requireOwn(enrollmentId, user);
        PremiumService service = premiumServices.findByCode(code).filter(PremiumService::isPublished)
            .orElseThrow(() -> ApiException.notFound("This service is not available right now."));
        if (enrollmentService.activeEntitlement(enrollment.getId(), service.getId()).isPresent()) {
            throw ApiException.conflict("You have already unlocked this service.");
        }
        return order(gateway, user, Type.PREMIUM_SERVICE, null, service, enrollment.getId(), service.getTitle(),
            service.getDescription(), service.getPrice(), service.getCurrency());
    }

    @Transactional(readOnly = true)
    public OrderView own(String ref, UserAccount user) {
        return view(requireOwn(ref, user), false);
    }

    @Transactional(readOnly = true)
    public List<OrderView> history() {
        return orders.findTop200ByOrderByIdDesc().stream().map(o -> view(o, true)).toList();
    }

    public PurchaseOrder requireOwn(String ref, UserAccount user) {
        return orders.findByPublicRef(ref).filter(o -> o.getUser().getId().equals(user.getId()))
            .orElseThrow(() -> ApiException.notFound("This order was not found."));
    }

    /** Handles a provider notification. Sending the same one again changes nothing. */
    @Transactional
    public void handleNotification(String body, String signature) {
        PaymentGateway.Event event = requireGateway().verify(body, signature);
        PurchaseOrder order = orders.findByProviderOrderId(event.providerOrderId())
            .orElseThrow(() -> ApiException.notFound("This order was not found."));
        if (payments.existsByEventId(event.eventId())) {
            return;
        }
        boolean rightAmount = event.amountMinor() == order.getAmountMinor() && order.getCurrency().equals(event.currency());
        boolean paid = event.status() == Status.PAID && rightAmount;
        payments.save(Payment.builder().orderId(order.getId()).eventId(event.eventId())
            .providerPaymentId(event.providerPaymentId())
            .status(event.status() == Status.PAID && !rightAmount ? "MISMATCH" : event.status().name())
            .amountMinor(event.amountMinor()).currency(event.currency()).build());

        if (event.status() == Status.PAID && !rightAmount) {
            notifications.notifyTeam("Check a payment", "The amount for order " + order.getPublicRef()
                + " does not match. Nothing was unlocked.", "/admin/enrollments");
            return;
        }
        if (order.getStatus() == Status.PAID) {
            return; // A late failure or a second success never undoes or repeats a paid order
        }
        if (paid) {
            complete(order, "payment provider");
        } else if (event.status() != Status.PENDING) {
            order.setStatus(event.status());
            order.setUpdatedAt(LocalDateTime.now());
            orders.save(order);
        }
    }

    /** Payment confirmed outside the website, for example a bank transfer, or a counselling-only program. */
    @Transactional
    public OrderView enrollByAdmin(String email, Long programId, String note, String actor) {
        UserAccount user = users.findFirstByEmailIgnoreCaseOrderById(email.trim())
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                "No account uses this email. Ask the student to create an account first."));
        Program program = programs.findById(programId)
            .orElseThrow(() -> ApiException.notFound("This program was not found."));
        if (enrollments.findByUserIdAndProgramId(user.getId(), programId).isPresent()) {
            throw ApiException.conflict("This student is already enrolled in this program.");
        }
        String ref = UUID.randomUUID().toString();
        PurchaseOrder order = orders.save(PurchaseOrder.builder().publicRef(ref).user(user)
            .purchaseType(Type.BASE_PROGRAM).program(program).itemTitle(program.getTitle())
            .termsSnapshot(program.getRefundTerms()).amountMinor(minor(program.getPrice()))
            .currency(program.getCurrency()).provider("MANUAL").providerOrderId("manual_" + ref).build());
        audit.record(actor, "PAYMENT_CONFIRMED_BY_HAND", "ORDER", order.getId(), note);
        complete(order, actor);
        return view(order, true);
    }

    private OrderView order(PaymentGateway gateway, UserAccount user, Type type, Program program, PremiumService service,
                            Long enrollmentId, String title, String terms, BigDecimal price, String currency) {
        long amount = minor(price);
        if (amount <= 0) {
            throw ApiException.conflict("This item has no price yet. Please request counselling.");
        }
        // Coming back to checkout reuses the open order, unless the price has changed since
        for (PurchaseOrder open : orders.findByUserIdAndStatusOrderByIdDesc(user.getId(), Status.PENDING)) {
            boolean sameItem = open.getPurchaseType() == type && (type == Type.BASE_PROGRAM
                ? open.getProgram().getId().equals(program.getId())
                : open.getPremiumService().getId().equals(service.getId()) && open.getEnrollmentId().equals(enrollmentId));
            if (sameItem && open.getProvider().equals(gateway.name())) {
                if (open.getAmountMinor() == amount && open.getCurrency().equals(currency)) {
                    return view(open, false);
                }
                open.setStatus(Status.CANCELLED);
                orders.save(open);
            }
        }
        String ref = UUID.randomUUID().toString();
        return view(orders.save(PurchaseOrder.builder().publicRef(ref).user(user).purchaseType(type).program(program)
            .premiumService(service).enrollmentId(enrollmentId).itemTitle(title).termsSnapshot(terms)
            .amountMinor(amount).currency(currency).provider(gateway.name())
            .providerOrderId(gateway.createProviderOrder(ref, amount, currency)).build()), false);
    }

    private void complete(PurchaseOrder order, String actor) {
        order.setStatus(Status.PAID);
        order.setUpdatedAt(LocalDateTime.now());
        orders.saveAndFlush(order);
        UserAccount user = order.getUser();
        if (order.getPurchaseType() == Type.BASE_PROGRAM) {
            if (enrollments.findByUserIdAndProgramId(user.getId(), order.getProgram().getId()).isPresent()) {
                warnPaidTwice(order);
                return;
            }
            enrollmentService.activate(user, order.getProgram(), actor);
            return;
        }
        PremiumService service = order.getPremiumService();
        if (enrollmentService.activeEntitlement(order.getEnrollmentId(), service.getId()).isPresent()) {
            warnPaidTwice(order);
            return;
        }
        entitlements.save(PremiumEntitlement.builder().enrollmentId(order.getEnrollmentId())
            .premiumServiceId(service.getId()).orderId(order.getId())
            .expiresAt(service.getAccessDays() == null ? null : LocalDateTime.now().plusDays(service.getAccessDays()))
            .build());
        audit.record(actor, "PREMIUM_UNLOCKED", "ENROLLMENT", order.getEnrollmentId(), service.getCode());
        notifications.notifyUser(user.getId(), service.getTitle() + " is unlocked", null, "/dashboard");
        notifications.notifyTeam("Premium service bought", CurrentUserService.label(user) + ": " + service.getTitle(),
            "/admin/enrollments");
    }

    private void warnPaidTwice(PurchaseOrder order) {
        notifications.notifyTeam("A student paid twice", "Order " + order.getPublicRef() + " for " + order.getItemTitle()
            + " may need a refund.", "/admin/enrollments");
    }

    private PaymentGateway requireGateway() {
        PaymentGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "Online payment is not open yet. Please request counselling and we will help you join.");
        }
        return gateway;
    }

    private static long minor(BigDecimal price) {
        return price == null ? 0 : price.movePointRight(2).longValueExact();
    }

    private OrderView view(PurchaseOrder o, boolean forStaff) {
        PaymentGateway gateway = gateways.getIfAvailable();
        boolean payable = o.getStatus() == Status.PENDING && gateway != null && gateway.name().equals(o.getProvider());
        return new OrderView(o.getPublicRef(), o.getProgram() == null ? null : o.getProgram().getId(), o.getItemTitle(),
            o.getAmountMinor(), o.getCurrency(), o.getStatus().name(), o.getPurchaseType().name(), o.getProvider(),
            payable ? gateway.checkoutUrl(o) : null, o.getCreatedAt(),
            forStaff ? CurrentUserService.label(o.getUser()) : null, forStaff ? o.getId() : null);
    }
}
