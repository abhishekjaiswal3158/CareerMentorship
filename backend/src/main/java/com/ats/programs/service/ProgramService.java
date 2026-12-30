package com.ats.programs.service;

import com.ats.common.exception.ApiException;
import com.ats.common.exception.ResourceNotFoundException;
import com.ats.enrollment.EnrollmentRepository;
import com.ats.payments.PurchaseOrderRepository;
import com.ats.programs.dto.*;
import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProgramService {

    private final ProgramRepository programRepository;
    private final PurchaseOrderRepository orderRepository;
    private final EnrollmentRepository enrollmentRepository;

    private static final int SUMMARY_DESCRIPTION_LENGTH = 200;

    // ── Public-facing methods ──────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ProgramSummaryDto> getAllPublishedPrograms() {
        return programRepository.findByPublishedTrue()
                .stream()
                .map(this::toSummaryDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ProgramSummaryDto> getPublishedProgramsByCategory(String category) {
        return programRepository.findByPublishedTrueAndCategory(category)
                .stream()
                .map(this::toSummaryDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProgramDetailDto getPublishedProgramById(Long id) {
        Program program = programRepository.findByIdAndPublishedTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Program", "id", id));
        return toDetailDto(program);
    }

    // ── Admin methods ──────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ProgramSummaryDto> getAllPrograms() {
        return programRepository.findAll()
                .stream()
                .map(this::toSummaryDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProgramDetailDto getProgramById(Long id) {
        Program program = programRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Program", "id", id));
        return toDetailDto(program);
    }

    @Transactional
    public ProgramDetailDto createProgram(CreateProgramRequest request) {
        Program program = Program.builder()
                .title(request.getTitle())
                .category(request.getCategory())
                .description(request.getDescription())
                .price(request.getPrice())
                .currency(request.getCurrency() != null ? request.getCurrency() : "INR")
                .durationInWeeks(request.getDurationInWeeks())
                .deliverables(request.getDeliverables())
                .faqs(request.getFaqs())
                .audience(request.getAudience())
                .eligibility(request.getEligibility())
                .programFormat(request.getProgramFormat())
                .sessionsInfo(request.getSessionsInfo())
                .outcomes(request.getOutcomes())
                .weeklyPlan(request.getWeeklyPlan())
                .refundTerms(request.getRefundTerms())
                .studyResources(request.getStudyResources())
                .directEnrollmentEnabled(request.isDirectEnrollmentEnabled())
                .published(request.isPublished())
                .build();

        Program saved = programRepository.save(program);
        return toDetailDto(saved);
    }

    @Transactional
    public ProgramDetailDto updateProgram(Long id, UpdateProgramRequest request) {
        Program program = programRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Program", "id", id));

        if (request.getTitle() != null) {
            program.setTitle(request.getTitle());
        }
        if (request.getCategory() != null) {
            program.setCategory(request.getCategory());
        }
        if (request.getDescription() != null) {
            program.setDescription(request.getDescription());
        }
        if (request.getPrice() != null) {
            program.setPrice(request.getPrice());
        }
        if (request.getCurrency() != null) {
            program.setCurrency(request.getCurrency());
        }
        if (request.getDurationInWeeks() != null) {
            program.setDurationInWeeks(request.getDurationInWeeks());
        }
        if (request.getDeliverables() != null) {
            program.setDeliverables(request.getDeliverables());
        }
        if (request.getFaqs() != null) {
            program.setFaqs(request.getFaqs());
        }
        if (request.getAudience() != null) {
            program.setAudience(request.getAudience());
        }
        if (request.getEligibility() != null) {
            program.setEligibility(request.getEligibility());
        }
        if (request.getProgramFormat() != null) {
            program.setProgramFormat(request.getProgramFormat());
        }
        if (request.getSessionsInfo() != null) {
            program.setSessionsInfo(request.getSessionsInfo());
        }
        if (request.getOutcomes() != null) {
            program.setOutcomes(request.getOutcomes());
        }
        if (request.getWeeklyPlan() != null) {
            program.setWeeklyPlan(request.getWeeklyPlan());
        }
        if (request.getRefundTerms() != null) {
            program.setRefundTerms(request.getRefundTerms());
        }
        if (request.getStudyResources() != null) {
            program.setStudyResources(request.getStudyResources());
        }
        if (request.getDirectEnrollmentEnabled() != null) {
            program.setDirectEnrollmentEnabled(request.getDirectEnrollmentEnabled());
        }
        if (request.getPublished() != null) {
            program.setPublished(request.getPublished());
        }

        Program updated = programRepository.save(program);
        return toDetailDto(updated);
    }

    @Transactional
    public void togglePublishStatus(Long id) {
        Program program = programRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Program", "id", id));
        program.setPublished(!program.isPublished());
        programRepository.save(program);
    }

    @Transactional
    public void deleteProgram(Long id) {
        Program program = programRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Program", "id", id));
        if (orderRepository.existsByProgramId(id) || enrollmentRepository.existsByProgramId(id)) {
            throw ApiException.conflict("Students have joined this program, so its records must stay. Unpublish it instead.");
        }
        programRepository.delete(program);
    }

    // ── Mappers ────────────────────────────────────────────────────────

    private ProgramSummaryDto toSummaryDto(Program program) {
        String truncatedDescription = truncateDescription(program.getDescription());

        return ProgramSummaryDto.builder()
                .id(program.getId())
                .title(program.getTitle())
                .category(program.getCategory())
                .description(truncatedDescription)
                .price(program.getPrice())
                .currency(program.getCurrency())
                .durationInWeeks(program.getDurationInWeeks())
                .directEnrollmentEnabled(program.isDirectEnrollmentEnabled())
                .published(program.isPublished())
                .build();
    }

    private ProgramDetailDto toDetailDto(Program program) {
        return ProgramDetailDto.builder()
                .id(program.getId())
                .title(program.getTitle())
                .category(program.getCategory())
                .description(program.getDescription())
                .price(program.getPrice())
                .currency(program.getCurrency())
                .durationInWeeks(program.getDurationInWeeks())
                .deliverables(program.getDeliverables())
                .faqs(program.getFaqs())
                .audience(program.getAudience())
                .eligibility(program.getEligibility())
                .programFormat(program.getProgramFormat())
                .sessionsInfo(program.getSessionsInfo())
                .outcomes(program.getOutcomes())
                .weeklyPlan(program.getWeeklyPlan())
                .refundTerms(program.getRefundTerms())
                .studyResources(program.getStudyResources())
                .directEnrollmentEnabled(program.isDirectEnrollmentEnabled())
                .published(program.isPublished())
                .build();
    }

    private String truncateDescription(String description) {
        if (description == null) {
            return null;
        }
        if (description.length() <= SUMMARY_DESCRIPTION_LENGTH) {
            return description;
        }
        return description.substring(0, SUMMARY_DESCRIPTION_LENGTH) + "...";
    }
}
