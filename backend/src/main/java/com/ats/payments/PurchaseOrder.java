package com.ats.payments;

import com.ats.auth.entity.UserAccount;
import com.ats.enrollment.PremiumService;
import com.ats.programs.entity.Program;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** What the buyer agreed to. Title, terms and price are copied, so later edits never change an old order. */
@Entity
@Table(name = "purchase_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrder {

    public enum Type { BASE_PROGRAM, PREMIUM_SERVICE }

    public enum Status { PENDING, PAID, FAILED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_ref", nullable = false, unique = true, length = 36)
    private String publicRef;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private UserAccount user;

    @Enumerated(EnumType.STRING)
    @Column(name = "purchase_type", nullable = false, length = 20, columnDefinition = "varchar(20)")
    private Type purchaseType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id")
    private Program program;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "premium_service_id")
    private PremiumService premiumService;

    /** For a premium service: the enrollment it is bought for. */
    @Column(name = "enrollment_id")
    private Long enrollmentId;

    @Column(name = "item_title", nullable = false, length = 200)
    private String itemTitle;

    @Column(name = "terms_snapshot", columnDefinition = "TEXT")
    private String termsSnapshot;

    /** In paise, so there is no rounding. */
    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false, length = 10)
    private String currency;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20)")
    private Status status = Status.PENDING;

    @Column(nullable = false, length = 30)
    private String provider;

    @Column(name = "provider_order_id", nullable = false, unique = true, length = 100)
    private String providerOrderId;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
