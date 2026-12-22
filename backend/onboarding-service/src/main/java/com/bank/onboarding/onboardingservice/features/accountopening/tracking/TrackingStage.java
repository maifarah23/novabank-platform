package com.bank.onboarding.onboardingservice.features.accountopening.tracking;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;

// What the customer sees. Internal statuses (PENDING_REVIEW, Submitted...) never reach the page
public enum TrackingStage {
    UNDER_REVIEW,
    APPROVED,
    ACCOUNT_OPENED,
    NOT_APPROVED;

    public static TrackingStage from(ApplicationStatus status) {
        return switch (status) {
            case SUBMITTED -> APPROVED;            // employee approved, account is being opened
            case COMPLETED -> ACCOUNT_OPENED;
            case REJECTED -> NOT_APPROVED;
            default -> UNDER_REVIEW;               // PENDING_REVIEW, ComplianceReview
        };
    }
}
