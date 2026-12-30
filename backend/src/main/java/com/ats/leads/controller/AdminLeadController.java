package com.ats.leads.controller;

import com.ats.auth.service.CurrentUserService;
import com.ats.leads.dto.LeadUpdateRequest;
import com.ats.leads.dto.LeadView;
import com.ats.leads.entity.LeadStatus;
import com.ats.leads.service.LeadAdminService;
import com.ats.programs.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/leads")
@RequiredArgsConstructor
public class AdminLeadController {

    private final LeadAdminService service;
    private final CurrentUserService currentUser;

    @GetMapping
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(required = false) String q, @RequestParam(required = false) LeadStatus status,
            @RequestParam(required = false) String source, @RequestParam(required = false) Long programId,
            @RequestParam(required = false) String assignedTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "false") boolean due,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        Page<LeadView> result = service.search(
            new LeadAdminService.Filter(q, status, source, programId, assignedTo, from, to, due), page, size);
        return ApiResponse.success(Map.of("items", result.getContent(), "total", result.getTotalElements(),
            "page", result.getNumber(), "pages", result.getTotalPages()));
    }

    @GetMapping("/export")
    public ResponseEntity<String> export(
            @RequestParam(required = false) String q, @RequestParam(required = false) LeadStatus status,
            @RequestParam(required = false) String source, @RequestParam(required = false) Long programId,
            @RequestParam(required = false) String assignedTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "false") boolean due, Authentication authentication) {
        String csv = service.exportCsv(
            new LeadAdminService.Filter(q, status, source, programId, assignedTo, from, to, due), actor(authentication));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"leads.csv\"")
            .body("\uFEFF" + csv);
    }

    @GetMapping("/{id}")
    public ApiResponse<LeadView> get(@PathVariable Long id) {
        return ApiResponse.success(service.get(id));
    }

    @PatchMapping("/{id}")
    public ApiResponse<LeadView> update(@PathVariable Long id, @Valid @RequestBody LeadUpdateRequest request,
                                        Authentication authentication) {
        return ApiResponse.success(service.update(id, request, actor(authentication)));
    }

    private String actor(Authentication authentication) {
        return CurrentUserService.label(currentUser.require(authentication));
    }
}
