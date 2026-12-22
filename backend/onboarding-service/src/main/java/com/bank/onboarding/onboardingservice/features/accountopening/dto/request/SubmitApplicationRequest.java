package com.bank.onboarding.onboardingservice.features.accountopening.dto.request;

import jakarta.validation.constraints.NotNull;

public record SubmitApplicationRequest(
        // Missing → 40001. false → 60008 (checked in the service, step B2)
        @NotNull(message = "Terms acceptance is required")
        Boolean termsAccepted
) {
}
