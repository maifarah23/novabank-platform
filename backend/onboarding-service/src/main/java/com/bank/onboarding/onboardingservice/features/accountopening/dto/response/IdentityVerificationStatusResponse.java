package com.bank.onboarding.onboardingservice.features.accountopening.dto.response;

public record IdentityVerificationStatusResponse (
        String sessionId,

        String providerStatus,

        String applicationStatus,

        boolean finished
){
}
