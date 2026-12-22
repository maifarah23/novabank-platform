package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.response;

import java.util.UUID;

public record OtpSentResponse(
        UUID journeyKey,
        String status,
        Integer currentStep,
        long expiresInSeconds,          // "It expires in 10:00"  → 600
        long resendAvailableInSeconds,  // "Resend code in 1:00"  → 60
        int remainingResends

) {
}
