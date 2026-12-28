package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.message;

public record ResumeEmailPayload(
        String toEmail,
        String firstName,
        String code,
        long validForSeconds
) {
}