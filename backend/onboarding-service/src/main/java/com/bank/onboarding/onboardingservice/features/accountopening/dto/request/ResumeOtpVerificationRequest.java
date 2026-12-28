package com.bank.onboarding.onboardingservice.features.accountopening.dto.request;

import com.bank.onboarding.onboardingservice.features.accountopening.validation.EgyptianNationalId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ResumeOtpVerificationRequest(
        @NotBlank(message = "National ID is required")
        @EgyptianNationalId
        String nationalId,

        @NotBlank(message = "Resume code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Resume code must be 6 digits")
        String code
) {
}
