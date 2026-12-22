package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// Body of "Verify email": { "code": "048213" }
public record VerifyOtpRequest(

        @NotBlank(message = "Verification code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Verification code must be 6 digits")
        String code
) {
}