package com.bank.onboarding.onboardingservice.features.accountopening.submission;

// Announced by submitApplication; the email is sent only after the DB commit
public record  ApplicationSubmittedEvent(
        String applicationRef,
        String email,
        String firstName
) {
}
