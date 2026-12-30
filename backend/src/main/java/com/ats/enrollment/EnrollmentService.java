package com.ats.enrollment;

import com.ats.audit.AuditService;
import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.auth.service.CurrentUserService;
import com.ats.common.exception.ApiException;
import com.ats.leads.service.LeadService;
import com.ats.notifications.NotificationService;
import com.ats.programs.entity.Program;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.ats.enrollment.Milestone.Status.*;

@Service
@RequiredArgsConstructor
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final MilestoneRepository milestones;
    private final PremiumServiceRepository premiumServices;
    private final PremiumEntitlementRepository entitlements;
    private final UserAccountRepository users;
    private final NotificationService notifications;
    private final AuditService audit;
    private final LeadService leads;

    /** Fields left out stay as they are. */
    public record StaffUpdate(Milestone.Status status, String feedback, LocalDateTime sessionAt, String meetingLink) {
    }

    /** Safe to call twice: the second call returns the enrollment that already exists. */
    @Transactional
    public Enrollment activate(UserAccount user, Program program, String actor) {
        Optional<Enrollment> existing = enrollments.findByUserIdAndProgramId(user.getId(), program.getId());
        if (existing.isPresent()) {
            return existing.get();
        }
        Enrollment enrollment = enrollments.saveAndFlush(Enrollment.builder().user(user).program(program).build());
        for (MilestoneCode code : MilestoneCode.values()) {
            milestones.save(Milestone.builder()
                .enrollmentId(enrollment.getId()).code(code).sequence(code.ordinal() + 1).build());
        }
        leads.markEnrolled(user, program);
        audit.record(actor, "ENROLLMENT_ACTIVATED", "ENROLLMENT", enrollment.getId(), program.getTitle());
        notifications.notifyUser(user.getId(), "You are enrolled in " + program.getTitle(),
            "Your five steps are ready. Start with Resume Preparation.", "/dashboard");
        notifications.notifyTeam("New enrollment", CurrentUserService.label(user) + " joined " + program.getTitle(),
            "/admin/enrollments");
        return enrollment;
    }

    @Transactional(readOnly = true)
    public List<EnrollmentViews.Detail> forStudent(UserAccount user) {
        return toDetails(enrollments.findByUserIdOrderByIdDesc(user.getId()), false);
    }

    @Transactional(readOnly = true)
    public List<EnrollmentViews.Detail> forMentor(UserAccount mentor) {
        return toDetails(enrollments.findByMentorIdOrderByIdDesc(mentor.getId()), true);
    }

    @Transactional(readOnly = true)
    public List<EnrollmentViews.Detail> forAdmin() {
        return toDetails(enrollments.findTop200ByOrderByIdDesc(), true);
    }

    @Transactional(readOnly = true)
    public EnrollmentViews.Detail own(Long id, UserAccount user) {
        return toDetails(List.of(requireOwn(id, user)), false).get(0);
    }

    /** The student starts a step or sends work for review. Only staff can complete a step. */
    @Transactional
    public EnrollmentViews.Detail studentSubmit(Long id, MilestoneCode code, String note, String link, UserAccount user) {
        Enrollment enrollment = requireOwn(id, user);
        List<Milestone> steps = milestones.findByEnrollmentIdOrderBySequence(id);
        Milestone step = pick(steps, code);
        requireActionable(steps, step);
        if (step.getStatus() == COMPLETED) {
            throw ApiException.conflict("This step is already complete.");
        }
        start(step);
        boolean sent = false;
        if (note != null && !note.isBlank()) {
            step.setStudentNote(note.trim());
            sent = true;
        }
        if (link != null && !link.isBlank()) {
            step.setStudentLink(link.trim());
            sent = true;
        }
        if (sent) {
            step.setSubmittedAt(LocalDateTime.now());
            String title = code.getTitle() + " is ready for review";
            String body = CurrentUserService.label(user) + ", " + enrollment.getProgram().getTitle();
            notifications.notifyTeam(title, body, "/admin/enrollments");
            if (enrollment.getMentor() != null) {
                notifications.notifyUser(enrollment.getMentor().getId(), title, body, "/mentor");
            }
        }
        milestones.saveAndFlush(step);
        return own(id, user);
    }

    @Transactional
    public EnrollmentViews.Detail staffUpdate(Long id, MilestoneCode code, StaffUpdate change, UserAccount staff) {
        Enrollment enrollment = enrollments.findById(id)
            .orElseThrow(() -> ApiException.notFound("This enrollment was not found."));
        boolean assignedMentor = enrollment.getMentor() != null
            && enrollment.getMentor().getId().equals(staff.getId())
            && !enrollment.getUser().getId().equals(staff.getId());
        if (!CurrentUserService.isAdmin(staff) && !assignedMentor) {
            throw ApiException.notFound("This enrollment was not found.");
        }
        List<Milestone> steps = milestones.findByEnrollmentIdOrderBySequence(id);
        Milestone step = pick(steps, code);
        String actor = CurrentUserService.label(staff);

        if (change.feedback() != null) {
            step.setFeedback(change.feedback().isBlank() ? null : change.feedback().trim());
        }
        if (change.sessionAt() != null) {
            step.setSessionAt(change.sessionAt());
        }
        if (change.meetingLink() != null) {
            step.setMeetingLink(change.meetingLink().isBlank() ? null : change.meetingLink().trim());
        }
        Milestone.Status before = step.getStatus();
        if (change.status() != null && change.status() != before) {
            changeStatus(steps, step, change.status(), actor);
        }
        if (step.getStatus() == COMPLETED && code.isInterview() && step.getFeedback() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Write the interview feedback before completing this step.");
        }
        milestones.saveAndFlush(step);
        audit.record(actor, "STEP_UPDATED", "ENROLLMENT", id, code + ": " + before + " to " + step.getStatus());
        String title = step.getStatus() == COMPLETED && before != COMPLETED
            ? code.getTitle() + " is complete" : code.getTitle() + " was updated";
        notifications.notifyUser(enrollment.getUser().getId(), title, enrollment.getProgram().getTitle(), "/dashboard");
        return toDetails(List.of(enrollment), true).get(0);
    }

    @Transactional
    public EnrollmentViews.Detail assignMentor(Long id, String email, String actor) {
        Enrollment enrollment = enrollments.findById(id)
            .orElseThrow(() -> ApiException.notFound("This enrollment was not found."));
        UserAccount mentor = null;
        if (email != null && !email.isBlank()) {
            mentor = users.findFirstByEmailIgnoreCaseOrderById(email.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                    "No account uses this email. Ask the mentor to create an account first."));
            if (mentor.getId().equals(enrollment.getUser().getId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "A student cannot be their own mentor.");
            }
            notifications.notifyUser(mentor.getId(), "You have a new student",
                CurrentUserService.label(enrollment.getUser()) + ", " + enrollment.getProgram().getTitle(), "/mentor");
        }
        enrollment.setMentor(mentor);
        enrollments.save(enrollment);
        audit.record(actor, "MENTOR_ASSIGNED", "ENROLLMENT", id, mentor == null ? "none" : mentor.getEmail());
        return toDetails(List.of(enrollment), true).get(0);
    }

    public Enrollment requireOwn(Long id, UserAccount user) {
        return enrollments.findById(id)
            .filter(e -> e.getUser().getId().equals(user.getId()))
            .orElseThrow(() -> ApiException.notFound("This enrollment was not found."));
    }

    public Optional<PremiumEntitlement> activeEntitlement(Long enrollmentId, Long serviceId) {
        return entitlements.findByEnrollmentIdIn(List.of(enrollmentId)).stream()
            .filter(e -> e.getPremiumServiceId().equals(serviceId) && e.isActive())
            .findFirst();
    }

    /** The paid content. Checked here on the server; the blurred card on the page is only a picture. */
    @Transactional(readOnly = true)
    public String premiumContent(Long enrollmentId, String code, UserAccount user) {
        Enrollment enrollment = requireOwn(enrollmentId, user);
        PremiumService service = premiumServices.findByCode(code)
            .orElseThrow(() -> ApiException.notFound("This service was not found."));
        if (activeEntitlement(enrollment.getId(), service.getId()).isEmpty()) {
            throw ApiException.forbidden("Unlock this service first.");
        }
        return service.getContent();
    }

    private void changeStatus(List<Milestone> steps, Milestone step, Milestone.Status next, String actor) {
        switch (next) {
            case IN_PROGRESS -> {
                requireActionable(steps, step);
                if (step.getStatus() == COMPLETED && steps.stream()
                        .anyMatch(s -> s.getSequence() > step.getSequence() && s.getStatus() != NOT_STARTED)) {
                    throw ApiException.conflict("A later step has already started, so this one cannot be reopened.");
                }
                step.setCompletedAt(null);
                step.setCompletedBy(null);
                start(step);
                step.setStatus(IN_PROGRESS);
            }
            case COMPLETED -> {
                requireActionable(steps, step);
                start(step);
                step.setStatus(COMPLETED);
                step.setCompletedAt(LocalDateTime.now());
                step.setCompletedBy(actor);
            }
            case NOT_STARTED -> throw new ApiException(HttpStatus.BAD_REQUEST, "A started step cannot go back to not started.");
        }
    }

    private void start(Milestone step) {
        if (step.getStatus() == NOT_STARTED) {
            step.setStatus(IN_PROGRESS);
        }
        if (step.getStartedAt() == null) {
            step.setStartedAt(LocalDateTime.now());
        }
    }

    private static Milestone pick(List<Milestone> steps, MilestoneCode code) {
        return steps.stream().filter(s -> s.getCode() == code).findFirst()
            .orElseThrow(() -> ApiException.notFound("This step was not found."));
    }

    private static boolean isActionable(List<Milestone> steps, Milestone step) {
        return steps.stream().allMatch(s -> s.getSequence() >= step.getSequence() || s.getStatus() == COMPLETED);
    }

    private static void requireActionable(List<Milestone> steps, Milestone step) {
        if (!isActionable(steps, step)) {
            throw ApiException.conflict("Finish the earlier steps first.");
        }
    }

    private List<EnrollmentViews.Detail> toDetails(List<Enrollment> list, boolean forStaff) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Enrollment::getId).toList();
        Map<Long, List<Milestone>> steps = milestones.findByEnrollmentIdInOrderBySequence(ids).stream()
            .collect(Collectors.groupingBy(Milestone::getEnrollmentId));
        List<PremiumService> services = premiumServices.findAll();
        List<PremiumEntitlement> owned = entitlements.findByEnrollmentIdIn(ids);
        return list.stream()
            .map(e -> toDetail(e, steps.getOrDefault(e.getId(), List.of()), services, owned, forStaff))
            .toList();
    }

    private EnrollmentViews.Detail toDetail(Enrollment e, List<Milestone> steps, List<PremiumService> services,
                                            List<PremiumEntitlement> owned, boolean forStaff) {
        int done = (int) steps.stream().filter(s -> s.getStatus() == COMPLETED).count();
        List<EnrollmentViews.Step> stepViews = steps.stream().map(s -> new EnrollmentViews.Step(
            s.getCode().name(), s.getCode().getTitle(), s.getCode().getDescription(), s.getCode().isInterview(),
            s.getSequence(), s.getStatus().name(), isActionable(steps, s), s.getStartedAt(), s.getCompletedAt(),
            s.getCompletedBy(), s.getStudentNote(), s.getStudentLink(), s.getSubmittedAt(), s.getFeedback(),
            s.getSessionAt(), s.getMeetingLink())).toList();
        List<EnrollmentViews.Premium> premium = services.stream().map(p -> {
            Optional<PremiumEntitlement> access = owned.stream()
                .filter(o -> o.getEnrollmentId().equals(e.getId()) && o.getPremiumServiceId().equals(p.getId()) && o.isActive())
                .findFirst();
            // A service taken off sale stays visible to people who already paid for it
            return !p.isPublished() && access.isEmpty() ? null : new EnrollmentViews.Premium(p.getCode(), p.getTitle(),
                p.getDescription(), p.getPrice(), p.getCurrency(), p.getAccessDays(), access.isPresent(),
                access.map(PremiumEntitlement::getExpiresAt).orElse(null));
        }).filter(Objects::nonNull).toList();
        Program program = e.getProgram();
        UserAccount student = e.getUser();
        return new EnrollmentViews.Detail(e.getId(), program.getId(), program.getTitle(), program.getCategory(),
            program.getStudyResources(), e.getStatus(), e.getActivatedAt(), done,
            steps.isEmpty() ? 0 : done * 100 / steps.size(), stepViews, premium,
            forStaff ? new EnrollmentViews.Student(student.getId(), student.getDisplayName(), student.getEmail()) : null,
            forStaff && e.getMentor() != null ? e.getMentor().getEmail() : null);
    }
}
