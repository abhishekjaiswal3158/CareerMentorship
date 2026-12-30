package com.ats.programs.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProgramRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must not exceed 200 characters")
    private String title;

    @NotBlank(message = "Category is required")
    @Size(max = 50, message = "Category must not exceed 50 characters")
    private String category;

    private String description;

    @DecimalMin(value = "0.0", inclusive = true, message = "Price must be zero or positive")
    private BigDecimal price;

    @Size(max = 10, message = "Currency code must not exceed 10 characters")
    private String currency;

    @Min(value = 1, message = "Duration must be at least 1 week")
    private Integer durationInWeeks;

    private String deliverables;

    private String faqs;
    private String audience;
    private String eligibility;
    private String programFormat;
    private String sessionsInfo;
    private String outcomes;
    private String weeklyPlan;
    private String refundTerms;
    private String studyResources;

    private boolean directEnrollmentEnabled;

    private boolean published;
}
