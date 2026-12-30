package com.ats.leads.dto;

import jakarta.validation.constraints.*;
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
    @Size(max = 150, message = "The name is too long")
    private String name;

    @Email(message = "Enter a valid email")
    @Size(max = 150)
    private String email;

    @Pattern(regexp = "^[+]?\\d{8,15}$", message = "Phone number must contain 8 to 15 digits with optional + sign")
    private String phone;

    @NotBlank(message = "Career goal is required")
    @Size(max = 1000, message = "The career goal is too long")
    private String careerGoal;

    @Size(max = 150)
    private String targetRole;

    @Size(max = 50)
    private String experienceLevel;

    @Size(max = 100)
    private String preferredTime;

    @Size(max = 2000, message = "The message is too long")
    private String message;

    @Size(max = 30)
    private String source;

    private Long programId;

    @NotBlank(message = "Preferred contact method is required")
    @Pattern(regexp = "(?i)EMAIL|PHONE|WHATSAPP", message = "Choose email, phone or WhatsApp")
    private String preferredMethod;

    /** Permission to reply to this request. Kept apart from marketing on purpose. */
    @AssertTrue(message = "Please agree to be contacted about this request")
    private boolean contactConsent;

    private boolean marketingConsent;
}
