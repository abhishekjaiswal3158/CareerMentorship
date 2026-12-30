package com.ats.enrollment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PremiumServiceRepository extends JpaRepository<PremiumService, Long> {
    List<PremiumService> findByPublishedTrueOrderById();
    Optional<PremiumService> findByCode(String code);
}
