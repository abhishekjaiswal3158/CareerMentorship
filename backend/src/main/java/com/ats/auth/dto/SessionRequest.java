package com.ats.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionRequest(@NotBlank @Size(max = 100) String code, @NotBlank @Size(max = 128) String verifier) {
}
