package com.ats.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LocalLoginRequest(
    @NotBlank(message = "Enter your email") @Size(max = 200) String email,
    @NotBlank(message = "Enter your password") @Size(max = 72, message = "The password is too long") String password) {
}
