package com.bank.onboarding.onboardingservice.features.accountopening.dto.request;

import com.bank.onboarding.onboardingservice.features.accountopening.validation.EgyptianNationalId;
import jakarta.validation.constraints.NotBlank;

public record ResumeOtpRequest(
        @NotBlank(message = "National ID is required")
        @EgyptianNationalId
        String nationalId
) {
}
