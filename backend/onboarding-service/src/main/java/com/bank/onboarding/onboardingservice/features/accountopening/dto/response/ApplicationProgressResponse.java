package com.bank.onboarding.onboardingservice.features.accountopening.dto.response;

import java.util.UUID;

public record ApplicationProgressResponse(

        UUID journeyKey,
        String status,
        Integer currentStep,
        boolean emailVerificationRequired,
        boolean otpSent                  // true = a NEW code was emailed by this request


) {
}
