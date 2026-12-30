package com.ats.leads.entity;


import com.ats.programs.entity.Program;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "leads")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Lead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "career_goal", nullable = false, columnDefinition = "TEXT")
    private String careerGoal;

    @Column(name = "target_role", length = 150)
    private String targetRole;

    @Column(name = "preferred_method", nullable = false, length = 30)
    private String preferredMethod;

    @Builder.Default
    @Column(name = "marketing_consent", nullable = false)
    private boolean marketingConsent = false;

    @Builder.Default
    @Column(name = "contact_consent", nullable = false)
    private boolean contactConsent = false;

    @Builder.Default
    @Column(name = "source", nullable = false, length = 30)
    private String source = "WEBSITE";

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30, columnDefinition = "varchar(30)")
    private LeadStatus status = LeadStatus.NEW;

    @Column(name = "experience_level", length = 50)
    private String experienceLevel;

    @Column(name = "preferred_time", length = 100)
    private String preferredTime;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Program program;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "assigned_to", length = 200)
    private String assignedTo;

    @Column(name = "follow_up_at")
    private LocalDateTime followUpAt;

    @Column(name = "counselling_at")
    private LocalDateTime counsellingAt;

    @Column(name = "last_contact_at")
    private LocalDateTime lastContactAt;

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
