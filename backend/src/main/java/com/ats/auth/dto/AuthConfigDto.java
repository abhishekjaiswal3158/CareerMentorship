package com.ats.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthConfigDto {
    private boolean authEnabled;
    private boolean entraConfigured;
    private boolean localEnabled;
    private String authority;
    private String clientId;
    private String apiScope;
}
