package com.ats.reports;

import com.ats.audit.AuditEvent;
import com.ats.audit.AuditEventRepository;
import com.ats.programs.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class ReportController {

    private static final String OPEN = "status NOT IN ('ENROLLED','NOT_INTERESTED','CLOSED')";

    private final JdbcTemplate jdbc;
    private final AuditEventRepository audit;

    @GetMapping("/reports")
    public ApiResponse<Map<String, Object>> reports() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("leads", count("SELECT COUNT(*) FROM leads"));
        r.put("counselled", count("SELECT COUNT(*) FROM leads WHERE counselling_at IS NOT NULL"));
        r.put("counselledAndEnrolled", count("SELECT COUNT(*) FROM leads WHERE counselling_at IS NOT NULL AND status = 'ENROLLED'"));
        r.put("followUpsDue", jdbc.queryForObject("SELECT COUNT(*) FROM leads WHERE " + OPEN
            + " AND (status = 'NEW' OR follow_up_at <= ?)", Long.class, LocalDateTime.now()));
        r.put("resumeChecks", count("SELECT COUNT(*) FROM resume_assessments"));
        r.put("activeEnrollments", count("SELECT COUNT(*) FROM enrollments WHERE status = 'ACTIVE'"));
        r.put("bySource", jdbc.queryForList("SELECT source AS label, COUNT(*) AS total FROM leads GROUP BY source ORDER BY total DESC"));
        r.put("byStatus", jdbc.queryForList("SELECT status AS label, COUNT(*) AS total FROM leads GROUP BY status ORDER BY total DESC"));
        r.put("byProgram", jdbc.queryForList("SELECT p.title AS label, COUNT(e.id) AS total FROM programs p "
            + "LEFT JOIN enrollments e ON e.program_id = p.id GROUP BY p.id, p.title ORDER BY total DESC, p.title"));
        // Test payments are shown apart, so they never look like income
        r.put("payments", jdbc.queryForList("SELECT provider, status, currency, COUNT(*) AS total, SUM(amount_minor) AS amount "
            + "FROM purchase_orders GROUP BY provider, status, currency ORDER BY provider, status"));
        return ApiResponse.success(r);
    }

    @GetMapping("/audit")
    public ApiResponse<List<AuditEvent>> audit() {
        return ApiResponse.success(audit.findTop100ByOrderByIdDesc());
    }

    private Long count(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
