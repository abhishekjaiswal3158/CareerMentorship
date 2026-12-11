package com.ats.leads.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeadRequest {

    @NotBlank(message = "Name is required")
    private String name;

    private String email;

    @Pattern(regexp = "^[+]?\\d{8,15}$", message = "Phone number must contain 8 to 15 digits with optional + sign")
    private String phone;

    @NotBlank(message = "Career goal is required")
    private String careerGoal;

    private String targetRole;

    @NotBlank(message = "Preferred contact method is required")
    private String preferredMethod;

    private boolean marketingConsent;
}
