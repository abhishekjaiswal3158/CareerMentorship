package com.ats.resumes.entity;

import com.ats.auth.entity.UserAccount;
import com.ats.programs.entity.Program;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "resume_assessments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Random and impossible to guess. This is the only way a report is addressed from outside. */
    @Column(name = "public_token", nullable = false, unique = true, updatable = false, length = 36)
    private String publicToken;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_file_id")
    private ResumeFile resumeFile;

    @Column(name = "target_role", nullable = false, length = 150)
    private String targetRole;

    @Column(name = "job_description", columnDefinition = "TEXT")
    private String jobDescription;

    @Column(name = "overall_score", nullable = false)
    private Integer overallScore;

    @Column(name = "structure_score", nullable = false)
    private Integer structureScore;

    @Column(name = "skills_score", nullable = false)
    private Integer skillsScore;

    @Column(name = "experience_score", nullable = false)
    private Integer experienceScore;

    @Column(name = "projects_score", nullable = false)
    private Integer projectsScore;

    @Column(name = "alignment_score", nullable = false)
    private Integer alignmentScore;

    @Column(name = "completeness_score", nullable = false)
    private Integer completenessScore;

    @Column(name = "feedback_json", nullable = false, columnDefinition = "TEXT")
    private String feedbackJson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recommended_program_id")
    private Program recommendedProgram;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserAccount user;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.publicToken == null) {
            this.publicToken = java.util.UUID.randomUUID().toString();
        }
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

