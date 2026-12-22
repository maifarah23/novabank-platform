package com.bank.onboarding.onboardingservice.features.accountopening.dto.response;

import java.time.LocalDateTime;

public record SubmitApplicationResponse(
        String applicationRef,        // APP-100001
        String status,                // PENDING_REVIEW after submit
        LocalDateTime submittedDate
) {
}
