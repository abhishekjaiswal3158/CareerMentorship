package com.ats.enrollment;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "premium_entitlements")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PremiumEntitlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Column(name = "premium_service_id", nullable = false)
    private Long premiumServiceId;

    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Builder.Default
    @Column(name = "activated_at", nullable = false)
    private LocalDateTime activatedAt = LocalDateTime.now();

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    public boolean isActive() {
        return expiresAt == null || expiresAt.isAfter(LocalDateTime.now());
    }
}
