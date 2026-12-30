package com.ats.resumes.repository;

import com.ats.resumes.entity.ResumeAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResumeAssessmentRepository extends JpaRepository<ResumeAssessment, Long> {
    List<ResumeAssessment> findTop10ByOrderByCreatedAtDesc();
    java.util.Optional<ResumeAssessment> findByPublicToken(String publicToken);
    List<ResumeAssessment> findByUserIsNullAndCreatedAtBefore(java.time.LocalDateTime cutoff);
    List<ResumeAssessment> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);
}

