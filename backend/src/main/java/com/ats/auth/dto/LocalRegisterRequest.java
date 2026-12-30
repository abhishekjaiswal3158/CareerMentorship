package com.ats.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LocalRegisterRequest(
    @NotBlank(message = "Enter your name") @Size(max = 150, message = "The name is too long") String name,
    @NotBlank(message = "Enter your email") @Email(message = "Enter a valid email") @Size(max = 200) String email,
    @NotBlank(message = "Choose a password")
    @Size(min = 10, max = 72, message = "Use 10 to 72 characters for the password") String password) {
}
