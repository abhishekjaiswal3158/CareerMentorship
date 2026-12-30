package com.ats.privacy;

import com.ats.audit.AuditService;
import com.ats.resumes.entity.ResumeAssessment;
import com.ats.resumes.repository.ResumeAssessmentRepository;
import com.ats.resumes.service.ResumeAssessmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Deletes old resumes uploaded without an account. Does nothing until the team sets ANONYMOUS_RESUME_DAYS. */
@Component
@RequiredArgsConstructor
public class ResumeRetentionJob {

    private final ResumeAssessmentRepository assessments;
    private final ResumeAssessmentService service;
    private final AuditService audit;

    @Value("${app.privacy.anonymous-resume-days:0}")
    private int days;

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void deleteOldResumes() {
        if (days <= 0) {
            return;
        }
        List<ResumeAssessment> old = assessments.findByUserIsNullAndCreatedAtBefore(LocalDateTime.now().minusDays(days));
        old.forEach(service::delete);
        if (!old.isEmpty()) {
            audit.record("system", "OLD_RESUMES_DELETED", "RESUME", null, old.size() + " reports older than " + days + " days");
        }
    }
}
