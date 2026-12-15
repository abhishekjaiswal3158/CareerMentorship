package com.ats.leads.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
