package com.ats.resumes.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiStatusDto {
    private boolean aiEnabled;
    private boolean aiConfigured;
    private String provider;
    private String model;
}
