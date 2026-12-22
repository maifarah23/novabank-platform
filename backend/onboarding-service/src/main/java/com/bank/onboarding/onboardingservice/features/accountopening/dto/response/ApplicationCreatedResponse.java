package com.bank.onboarding.onboardingservice.features.accountopening.dto.response;

import java.util.UUID;

public record ApplicationCreatedResponse(
        UUID journeyKey,
        String accessToken,
        String status,
        Integer currentStep

) {
}
