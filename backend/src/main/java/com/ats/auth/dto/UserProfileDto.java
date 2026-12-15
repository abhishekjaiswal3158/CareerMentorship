package com.ats.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileDto {
    private Long id;
    private String subject;
    private String email;
    private String displayName;
    private String role;
    private boolean admin;
    private LocalDateTime lastLoginAt;
}
