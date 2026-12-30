package com.ats.enrollment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PremiumEntitlementRepository extends JpaRepository<PremiumEntitlement, Long> {
    List<PremiumEntitlement> findByEnrollmentIdIn(Collection<Long> enrollmentIds);
}
