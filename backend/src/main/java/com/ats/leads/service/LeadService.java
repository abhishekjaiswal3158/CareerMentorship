package com.ats.leads.service;

import com.ats.leads.dto.LeadRequest;
import com.ats.leads.dto.LeadResponse;
import com.ats.leads.entity.Lead;
import com.ats.leads.repository.LeadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LeadService {

    private final LeadRepository leadRepository;

    @Transactional
    public LeadResponse createLead(LeadRequest request) {
        if ((request.getEmail() == null || request.getEmail().isBlank()) &&
                (request.getPhone() == null || request.getPhone().isBlank())) {
            throw new IllegalArgumentException("Either email or phone is required.");
        }

        String preferredMethod = request.getPreferredMethod();
        if (preferredMethod == null || preferredMethod.isBlank()) {
            preferredMethod = "EMAIL";
        }

        Lead lead = Lead.builder()
                .name(request.getName().trim())
                .email(request.getEmail() != null ? request.getEmail().trim() : null)
                .phone(request.getPhone() != null ? request.getPhone().trim() : null)
                .careerGoal(request.getCareerGoal().trim())
                .targetRole(request.getTargetRole() != null ? request.getTargetRole().trim() : null)
                .preferredMethod(preferredMethod.toUpperCase())
                .marketingConsent(request.isMarketingConsent())
                .build();

        Lead saved = leadRepository.save(lead);

        return LeadResponse.builder()
                .id(saved.getId())
                .name(saved.getName())
                .email(saved.getEmail())
                .phone(saved.getPhone())
                .preferredMethod(saved.getPreferredMethod())
                .message("Your callback request has been received. Our team will contact you soon.")
                .build();
    }
}
