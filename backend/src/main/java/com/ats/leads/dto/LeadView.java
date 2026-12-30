package com.ats.leads.dto;

import com.ats.leads.entity.Lead;
import com.ats.leads.entity.LeadActivity;
import com.ats.leads.entity.LeadStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LeadView(
    Long id, String name, String email, String phone, String careerGoal, String targetRole, String experienceLevel,
    String preferredMethod, String preferredTime, String message, String source, LeadStatus status, String programTitle,
    boolean contactConsent, boolean marketingConsent, String assignedTo, LocalDateTime followUpAt,
    LocalDateTime counsellingAt, LocalDateTime lastContactAt, LocalDateTime createdAt,
    List<LeadActivity> activities, List<String> enrollments) {

    public static LeadView of(Lead l, List<LeadActivity> activities, List<String> enrollments) {
        return new LeadView(l.getId(), l.getName(), l.getEmail(), l.getPhone(), l.getCareerGoal(), l.getTargetRole(),
            l.getExperienceLevel(), l.getPreferredMethod(), l.getPreferredTime(), l.getMessage(), l.getSource(),
            l.getStatus(), l.getProgram() == null ? null : l.getProgram().getTitle(), l.isContactConsent(),
            l.isMarketingConsent(), l.getAssignedTo(), l.getFollowUpAt(), l.getCounsellingAt(), l.getLastContactAt(),
            l.getCreatedAt(), activities, enrollments);
    }
}
