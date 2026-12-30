package com.ats.enrollment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {
    List<Milestone> findByEnrollmentIdOrderBySequence(Long enrollmentId);
    List<Milestone> findByEnrollmentIdInOrderBySequence(Collection<Long> enrollmentIds);
}
