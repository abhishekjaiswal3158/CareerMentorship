package com.ats.leads.service;

import com.ats.auth.entity.UserAccount;
import com.ats.leads.dto.LeadRequest;
import com.ats.leads.dto.LeadResponse;
import com.ats.leads.entity.Lead;
import com.ats.leads.entity.LeadActivity;
import com.ats.leads.entity.LeadStatus;
import com.ats.leads.repository.LeadActivityRepository;
import com.ats.leads.repository.LeadRepository;
import com.ats.notifications.NotificationService;
import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class LeadService {

    private static final Set<String> SOURCES =
        Set.of("CHATBOT", "PROGRAM_PAGE", "PROGRAM_FINDER", "RESUME_REPORT", "WEBSITE", "DASHBOARD");

    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final ProgramRepository programRepository;
    private final NotificationService notifications;

    @Transactional
    public LeadResponse createLead(LeadRequest request) {
        return createLead(request, null);
    }

    @Transactional
    public LeadResponse createLead(LeadRequest request, UserAccount user) {
        String email = clean(request.getEmail());
        String phone = clean(request.getPhone());
        if (email == null && phone == null) {
            throw new IllegalArgumentException("Either email or phone is required.");
        }
        if (!request.isContactConsent()) {
            throw new IllegalArgumentException("Please agree to be contacted about this request.");
        }
        String source = request.getSource() == null ? "WEBSITE" : request.getSource().toUpperCase(Locale.ROOT);
        String method = clean(request.getPreferredMethod());
        Program program = request.getProgramId() == null ? null
            : programRepository.findByIdAndPublishedTrue(request.getProgramId()).orElse(null);

        Lead saved = leadRepository.save(Lead.builder()
                .name(request.getName().trim())
                .email(email)
                .phone(phone)
                .careerGoal(request.getCareerGoal().trim())
                .targetRole(clean(request.getTargetRole()))
                .experienceLevel(clean(request.getExperienceLevel()))
                .preferredMethod(method == null ? "EMAIL" : method.toUpperCase(Locale.ROOT))
                .preferredTime(clean(request.getPreferredTime()))
                .message(clean(request.getMessage()))
                .source(SOURCES.contains(source) ? source : "WEBSITE")
                .program(program)
                .userId(user == null ? null : user.getId())
                .contactConsent(true)
                .marketingConsent(request.isMarketingConsent())
                .build());
        log(saved, "visitor", "CREATED", "Request received");
        notifications.notifyTeam("New request from " + saved.getName(),
            program == null ? saved.getCareerGoal() : program.getTitle(), "/admin/leads");

        return LeadResponse.builder()
                .id(saved.getId())
                .name(saved.getName())
                .email(saved.getEmail())
                .phone(saved.getPhone())
                .preferredMethod(saved.getPreferredMethod())
                .message("Your callback request has been received. Our team will contact you soon.")
                .build();
    }

    @Transactional
    public void markPaymentPending(UserAccount user, Program program) {
        move(user, program, LeadStatus.PAYMENT_PENDING, "Started checkout for ");
    }

    @Transactional
    public void markEnrolled(UserAccount user, Program program) {
        move(user, program, LeadStatus.ENROLLED, "Enrolled in ");
    }

    private void move(UserAccount user, Program program, LeadStatus next, String text) {
        Set<Lead> matches = new LinkedHashSet<>(leadRepository.findByUserId(user.getId()));
        if (user.getEmail() != null) {
            matches.addAll(leadRepository.findByEmailIgnoreCase(user.getEmail()));
        }
        for (Lead lead : matches) {
            if (lead.getStatus().isOpen() && lead.getStatus() != next) {
                lead.setStatus(next);
                lead.setUserId(user.getId());
                lead.setUpdatedAt(LocalDateTime.now());
                leadRepository.save(lead);
                log(lead, "website", "STATUS", text + program.getTitle());
            }
        }
    }

    private void log(Lead lead, String actor, String type, String detail) {
        activityRepository.save(LeadActivity.builder().leadId(lead.getId()).actor(actor).type(type).detail(detail).build());
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
