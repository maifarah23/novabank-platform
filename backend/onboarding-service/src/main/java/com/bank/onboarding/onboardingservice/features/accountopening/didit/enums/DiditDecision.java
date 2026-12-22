package com.bank.onboarding.onboardingservice.features.accountopening.didit.enums;

import java.util.Arrays;

public enum DiditDecision {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    IN_REVIEW("In Review"),
    APPROVED("Approved"),
    DECLINED("Declined"),
    ABANDONED("Abandoned"),
    EXPIRED("Expired");

    private final String dbValue;
    DiditDecision(final String dbValue) {
        this.dbValue = dbValue;
    }
    public String getDbValue() {
        return dbValue;
    }

    public static DiditDecision fromDbValue(String value) {
        return Arrays.stream(values())
                .filter(decision -> decision.dbValue.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown Didit decision: " + value));
    }

    public boolean isFinal() {
        return switch (this) {
            case APPROVED, DECLINED, ABANDONED, EXPIRED -> true;
            default -> false;
        };
    }

    public boolean isFailure() {
        return switch (this) {
            case DECLINED, ABANDONED, EXPIRED -> true;
            default -> false;
        };
    }
}
