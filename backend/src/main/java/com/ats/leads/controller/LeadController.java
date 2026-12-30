package com.ats.leads.controller;

import com.ats.auth.service.CurrentUserService;
import com.ats.leads.dto.LeadRequest;
import com.ats.leads.dto.LeadResponse;
import com.ats.leads.service.LeadService;
import com.ats.programs.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class LeadController {

    private final LeadService leadService;
    private final CurrentUserService currentUser;

    @PostMapping({"/leads", "/chat/lead", "/counselling-requests"})
    public ResponseEntity<ApiResponse<LeadResponse>> createLead(@Valid @RequestBody LeadRequest request,
                                                                Authentication authentication) {
        LeadResponse response = leadService.createLead(request, currentUser.find(authentication).orElse(null));
        return new ResponseEntity<>(ApiResponse.success("Lead created successfully", response), HttpStatus.CREATED);
    }
}
