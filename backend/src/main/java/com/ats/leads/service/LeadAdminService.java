package com.ats.leads.service;

import com.ats.audit.AuditService;
import com.ats.common.exception.ApiException;
import com.ats.enrollment.EnrollmentRepository;
import com.ats.leads.dto.LeadUpdateRequest;
import com.ats.leads.dto.LeadView;
import com.ats.leads.entity.Lead;
import com.ats.leads.entity.LeadActivity;
import com.ats.leads.entity.LeadStatus;
import com.ats.leads.repository.LeadActivityRepository;
import com.ats.leads.repository.LeadRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class LeadAdminService {

    private static final int EXPORT_LIMIT = 5000;
    private static final List<LeadStatus> OPEN = List.of(LeadStatus.values()).stream().filter(LeadStatus::isOpen).toList();

    private final LeadRepository leads;
    private final LeadActivityRepository activities;
    private final EnrollmentRepository enrollments;
    private final AuditService audit;

    public record Filter(String q, LeadStatus status, String source, Long programId, String assignedTo,
                         LocalDate from, LocalDate to, boolean due) {
    }

    @Transactional(readOnly = true)
    public Page<LeadView> search(Filter filter, int page, int size) {
        PageRequest request = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "id"));
        return leads.findAll(matching(filter), request).map(l -> LeadView.of(l, null, null));
    }

    @Transactional(readOnly = true)
    public LeadView get(Long id) {
        return detail(find(id));
    }

    @Transactional
    public LeadView update(Long id, LeadUpdateRequest request, String actor) {
        Lead lead = find(id);
        String note = request.note() == null ? "" : request.note().trim();
        LeadStatus next = request.status();

        if (next != null && next != lead.getStatus()) {
            if (next == LeadStatus.CLOSED && note.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Add a note with the reason before closing this lead.");
            }
            LocalDateTime counselling = request.counsellingAt() != null ? request.counsellingAt() : lead.getCounsellingAt();
            if (next == LeadStatus.COUNSELLING_SCHEDULED && counselling == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Choose the counselling date and time first.");
            }
            String change = lead.getStatus() + " to " + next;
            lead.setStatus(next);
            if (next == LeadStatus.CONTACTED) {
                lead.setLastContactAt(LocalDateTime.now());
            }
            log(lead, actor, "STATUS", change);
            audit.record(actor, "LEAD_STATUS", "LEAD", id, change);
        }
        if (request.assignedTo() != null) {
            String owner = request.assignedTo().isBlank() ? null : request.assignedTo().trim();
            if (!Objects.equals(owner, lead.getAssignedTo())) {
                lead.setAssignedTo(owner);
                log(lead, actor, "OWNER", owner == null ? "Owner removed" : "Given to " + owner);
                audit.record(actor, "LEAD_OWNER", "LEAD", id, owner);
            }
        }
        if (request.clearFollowUp()) {
            lead.setFollowUpAt(null);
        } else if (request.followUpAt() != null && !request.followUpAt().equals(lead.getFollowUpAt())) {
            lead.setFollowUpAt(request.followUpAt());
            log(lead, actor, "FOLLOW_UP", "Follow up on " + request.followUpAt());
        }
        if (request.counsellingAt() != null && !request.counsellingAt().equals(lead.getCounsellingAt())) {
            lead.setCounsellingAt(request.counsellingAt());
            log(lead, actor, "COUNSELLING", "Counselling on " + request.counsellingAt());
        }
        if (!note.isEmpty()) {
            log(lead, actor, "NOTE", note);
        }
        lead.setUpdatedAt(LocalDateTime.now());
        return detail(leads.save(lead));
    }

    @Transactional
    public String exportCsv(Filter filter, String actor) {
        StringBuilder csv = new StringBuilder(
            "Id,Name,Email,Phone,Career goal,Program,Source,Owner,Status,Last contact,Next follow-up,Created\r\n");
        leads.findAll(matching(filter), PageRequest.of(0, EXPORT_LIMIT, Sort.by(Sort.Direction.DESC, "id")))
            .forEach(l -> csv.append(String.join(",",
                cell(l.getId()), cell(l.getName()), cell(l.getEmail()), cell(l.getPhone()), cell(l.getCareerGoal()),
                cell(l.getProgram() == null ? null : l.getProgram().getTitle()), cell(l.getSource()),
                cell(l.getAssignedTo()), cell(l.getStatus()), cell(l.getLastContactAt()), cell(l.getFollowUpAt()),
                cell(l.getCreatedAt()))).append("\r\n"));
        audit.record(actor, "LEAD_EXPORT", "LEAD", null, null);
        return csv.toString();
    }

    /** A cell starting with = + - or @ would run as a formula in Excel, so it gets a leading quote. */
    static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    private Specification<Lead> matching(Filter f) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                all.add(cb.or(
                    cb.like(cb.lower(root.get("name")), like, '\\'),
                    cb.like(cb.lower(root.get("email")), like, '\\'),
                    cb.like(root.get("phone"), like, '\\'),
                    cb.like(cb.lower(root.get("careerGoal")), like, '\\')));
            }
            if (f.status() != null) {
                all.add(cb.equal(root.get("status"), f.status()));
            }
            if (f.source() != null && !f.source().isBlank()) {
                all.add(cb.equal(root.get("source"), f.source()));
            }
            if (f.programId() != null) {
                all.add(cb.equal(root.get("program").get("id"), f.programId()));
            }
            if (f.assignedTo() != null && !f.assignedTo().isBlank()) {
                all.add(cb.equal(cb.lower(root.get("assignedTo")), f.assignedTo().trim().toLowerCase(Locale.ROOT)));
            }
            if (f.from() != null) {
                all.add(cb.greaterThanOrEqualTo(root.get("createdAt"), f.from().atStartOfDay()));
            }
            if (f.to() != null) {
                all.add(cb.lessThan(root.get("createdAt"), f.to().plusDays(1).atStartOfDay()));
            }
            if (f.due()) {
                // Waiting on the team: a passed follow-up date, or a new lead nobody has contacted
                all.add(root.get("status").in(OPEN));
                all.add(cb.or(cb.lessThanOrEqualTo(root.get("followUpAt"), LocalDateTime.now()),
                    cb.equal(root.get("status"), LeadStatus.NEW)));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    private Lead find(Long id) {
        return leads.findById(id).orElseThrow(() -> ApiException.notFound("This lead was not found."));
    }

    private LeadView detail(Lead lead) {
        List<String> enrolled = lead.getUserId() == null ? List.of()
            : enrollments.findByUserIdOrderByIdDesc(lead.getUserId()).stream()
                .map(e -> e.getProgram().getTitle() + ": " + e.getStatus()).toList();
        return LeadView.of(lead, activities.findByLeadIdOrderByIdDesc(lead.getId()), enrolled);
    }

    private void log(Lead lead, String actor, String type, String detail) {
        activities.save(LeadActivity.builder().leadId(lead.getId()).actor(actor).type(type).detail(detail).build());
    }
}
