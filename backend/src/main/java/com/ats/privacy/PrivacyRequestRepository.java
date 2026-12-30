package com.ats.privacy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrivacyRequestRepository extends JpaRepository<PrivacyRequest, Long> {
    List<PrivacyRequest> findTop200ByOrderByIdDesc();
}
