package com.bank.onboarding.onboardingservice.features.accountopening.enums;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

public enum ApplicationStatus {
    DRAFT("Draft"),
    EMAIL_PENDING_VERIFICATION("EmailPendingVerification"),
    EMAIL_VERIFIED("EmailVerified"),
    VERIFICATION_PENDING("VerificationPending"),
    VERIFIED("Verified"),
    VERIFICATION_FAILED("VerificationFailed"),
    MANUAL_REVIEW("ManualReview"),
    PENDING_REVIEW("PENDING_REVIEW"),
    SUBMITTED("Submitted"),
    COMPLIANCE_REVIEW("ComplianceReview"),
    COMPLETED("Completed"),
    REJECTED("Rejected"),
    EXPIRED("Expired");

    private final String dbValue;

    ApplicationStatus(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public static ApplicationStatus fromDbValue(String value){
        return  Arrays.stream(values())
                .filter(status -> status.dbValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown application status: " + value));
    }

    public boolean isOpen() {
        return switch (this) {
            case DRAFT, EMAIL_PENDING_VERIFICATION, EMAIL_VERIFIED,
                 VERIFICATION_PENDING, VERIFICATION_FAILED -> true;
            default -> false;
        };
    }

    public static final Set<ApplicationStatus> ACTIVE_STATUSES = EnumSet.of(
            DRAFT, EMAIL_PENDING_VERIFICATION, EMAIL_VERIFIED,
            VERIFICATION_PENDING, VERIFIED, VERIFICATION_FAILED,
            MANUAL_REVIEW, PENDING_REVIEW, SUBMITTED, COMPLIANCE_REVIEW);}
