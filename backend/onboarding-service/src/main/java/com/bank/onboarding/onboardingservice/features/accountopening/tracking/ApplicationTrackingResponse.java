package com.bank.onboarding.onboardingservice.features.accountopening.tracking;

import java.time.LocalDateTime;
import java.util.List;

// Same answer for both ways in: after Submit (token) and lookup (number + email)
// No email, ID number or phone on purpose
public record ApplicationTrackingResponse(
        String applicationRef,
        String firstName,
        TrackingStage stage,
        LocalDateTime submittedDate,
        LocalDateTime lastUpdated,
        List<TimelineStep> timeline
) {

    public enum StepName { SUBMITTED, UNDER_REVIEW, DECISION, ACCOUNT_OPENED }

    public enum StepState { DONE, CURRENT, UPCOMING, FAILED }

    // date = when the step was reached (null if not reached yet)
    public record TimelineStep(StepName step, StepState state, LocalDateTime date) {
    }
}
