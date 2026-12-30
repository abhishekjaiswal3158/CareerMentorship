package com.ats.programs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProgramDetailDto {

    private Long id;
    private String title;
    private String category;
    private String description;
    private BigDecimal price;
    private String currency;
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
