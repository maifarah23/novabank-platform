package com.bank.onboarding.onboardingservice.features.accountopening.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record ApplicationDetailsResponse(
        UUID journeyKey,
        String applicationRef,
        String status,              // "EmailPendingVerification"
        Integer currentStep,        // 1..4

        // Step 1 data (full values, so page 1 can be filled again after "Previous")
        String firstName,
        String lastName,
        LocalDate birthDate,
        String nationality,
        String nationalId,
        String phone,
        String email,
        String maskedEmail,         // "m***@gmail.com" for page 2

        EmailVerificationInfo emailVerification
) {
    // Step 2 state, computed from the DB row at the moment of the request
    public record EmailVerificationInfo(
            boolean verified,
            long expiresInSeconds,          // 0 = no valid code (expired / none / verified)
            long resendAvailableInSeconds,  // 0 = "Resend" can be pressed now
            int remainingResends,
            int remainingAttempts           // 0 = locked → user must press Resend
    ) {
    }
}
