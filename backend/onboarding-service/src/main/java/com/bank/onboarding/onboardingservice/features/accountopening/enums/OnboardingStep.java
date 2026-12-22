package com.bank.onboarding.onboardingservice.features.accountopening.enums;

import java.util.Arrays;

public enum OnboardingStep {
    PERSONAL_DETAILS(1),
    EMAIL_VERIFICATION(2),
    IDENTITY_VERIFICATION(3),
    REVIEW(4);

    private final int stepNumber;

    OnboardingStep(int stepNumber) {
        this.stepNumber = stepNumber;
    }

    public int getStepNumber() {
        return stepNumber;
    }

    public static OnboardingStep fromStepNumber(int number) {
        return Arrays.stream(values())
                .filter(step -> step.stepNumber == number)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown onboarding step: " + number));
    }

    public boolean isLast() {
        return this == REVIEW;
    }

}
