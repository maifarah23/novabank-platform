
package com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response;

public record StartIdentityVerificationResponse(

        String sessionId,

        String verificationUrl,

        String providerStatus

) {
}
