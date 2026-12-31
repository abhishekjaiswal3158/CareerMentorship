package com.ats.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The signed note from Google's window, and the secret value of the browser that asked for it. */
public record GoogleSignInRequest(@NotBlank @Size(max = 5000) String credential,
                                  @NotBlank @Size(max = 128) String verifier) {
}
