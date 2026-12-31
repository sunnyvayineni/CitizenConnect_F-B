package com.citizenconnect.backend.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CompleteOnboardingRequest(
        @NotBlank String name,
        @NotBlank @Pattern(regexp = "^[0-9+() -]{7,20}$") String phoneNumber
) {
}
