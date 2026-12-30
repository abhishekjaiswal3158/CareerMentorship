package com.ats.programs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "programs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Program {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "price", precision = 10, scale = 2)
    private BigDecimal price;

    @Builder.Default
    @Column(name = "currency", length = 10)
    private String currency = "INR";

    @Column(name = "duration_in_weeks")
    private Integer durationInWeeks;

    @Column(name = "deliverables", columnDefinition = "TEXT")
    private String deliverables;

    @Column(name = "faqs", columnDefinition = "TEXT")
    private String faqs;

    @Column(name = "audience", columnDefinition = "TEXT")
    private String audience;

    @Column(name = "eligibility", columnDefinition = "TEXT")
    private String eligibility;

    @Column(name = "program_format", columnDefinition = "TEXT")
    private String programFormat;

    @Column(name = "sessions_info", columnDefinition = "TEXT")
    private String sessionsInfo;

    @Column(name = "outcomes", columnDefinition = "TEXT")
    private String outcomes;

    @Column(name = "weekly_plan", columnDefinition = "TEXT")
    private String weeklyPlan;

    @Column(name = "refund_terms", columnDefinition = "TEXT")
    private String refundTerms;

    @Column(name = "study_resources", columnDefinition = "TEXT")
    private String studyResources;

    @Builder.Default
    @Column(name = "direct_enrollment_enabled")
    private boolean directEnrollmentEnabled = false;

    @Builder.Default
    @Column(name = "published")
    private boolean published = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
