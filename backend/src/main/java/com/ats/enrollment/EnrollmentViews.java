package com.ats.enrollment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class EnrollmentViews {

    private EnrollmentViews() {
    }

    /** actionable: the step before it is finished, so work can happen here now. */
    public record Step(String code, String title, String description, boolean interview, int sequence, String status,
                       boolean actionable, LocalDateTime startedAt, LocalDateTime completedAt, String completedBy,
                       String studentNote, String studentLink, LocalDateTime submittedAt, String feedback,
                       LocalDateTime sessionAt, String meetingLink) {
    }

    public record Premium(String code, String title, String description, BigDecimal price, String currency,
                          Integer accessDays, boolean unlocked, LocalDateTime expiresAt) {
    }

    public record Student(Long id, String name, String email) {
    }

    public record Detail(Long id, Long programId, String programTitle, String programCategory, String studyResources,
                         String status, LocalDateTime activatedAt, int completedSteps, int progressPercent,
                         List<Step> steps, List<Premium> premium, Student student, String mentorEmail) {
    }
}
