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
    private boolean directEnrollmentEnabled;
    private boolean published;
}
