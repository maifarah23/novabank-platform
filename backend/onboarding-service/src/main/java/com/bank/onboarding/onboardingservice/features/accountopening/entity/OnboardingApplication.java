package com.bank.onboarding.onboardingservice.features.accountopening.entity;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.OnboardingStep;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "OnboardingApplications", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OnboardingApplication {

    // ---------- Keys ----------
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ApplicationID")
    @Setter(AccessLevel.NONE)
    private Integer applicationId;

    @Column(name = "ApplicationRef", length = 30)
    private String applicationRef;

    @Column(name = "JourneyKey", nullable = false, unique = true, updatable = false)
    @Setter(AccessLevel.NONE)
    private UUID journeyKey;

    @Column(name = "AccessTokenHash", nullable = false, length = 32)
    private byte[] accessTokenHash;

    // ---------- Step 1: personal details ----------
    @Column(name = "FirstName", nullable = false, length = 50)
    private String firstName;

    @Column(name = "LastName", nullable = false, length = 50)
    private String lastName;

    @Column(name = "DateOfBirth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "NationalityCode", nullable = false, length = 2)
    private String nationalityCode;

    @Column(name = "IDNumber", nullable = false, length = 20)
    private String idNumber;

    @Column(name = "Mobile", nullable = false, length = 30)
    private String mobile;

    @Column(name = "Email", nullable = false, length = 100)
    private String email;

    // ---------- Step 2: email OTP (6 fields) ----------
    @Column(name = "OTPHash", length = 32)
    private byte[] otpHash;

    @Column(name = "OTPExpiresAt")
    private LocalDateTime otpExpiresAt;

    @Column(name = "OTPAttempts", nullable = false)
    private Short otpAttempts;

    @Column(name = "EmailVerifiedAt")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "OTPSentAt")
    private LocalDateTime otpSentAt;

    @Column(name = "OTPResendCount", nullable = false)
    private Short otpResendCount;

    // ---------- Resume application OTP ----------
    @Column(name = "ResumeOTPHash", length = 32)
    private byte[] resumeOtpHash;

    @Column(name = "ResumeOTPExpiresAt")
    private LocalDateTime resumeOtpExpiresAt;

    @Column(name = "ResumeOTPAttempts", nullable = false)
    private Short resumeOtpAttempts;

    @Column(name = "ResumeOTPSentAt")
    private LocalDateTime resumeOtpSentAt;

    @Column(name = "ResumeOTPResendCount", nullable = false)
    private Short resumeOtpResendCount;

    // ---------- Status and progress ----------
    @Column(name = "Status", nullable = false, length = 30)
    @Setter(AccessLevel.NONE)   // change it only through changeStatus(...)
    private ApplicationStatus status;

    @Column(name = "CurrentStep", nullable = false)
    private OnboardingStep currentStep;

    // ---------- Step 4: review and consent ----------
    @Column(name = "TermsAcceptedAt")
    private LocalDateTime termsAcceptedAt;

    @Column(name = "PrivacyNoticeVersion", length = 20)
    private String privacyNoticeVersion;

    @Column(name = "MarketingConsent", nullable = false)
    private Boolean marketingConsent;

    // ---------- References from other services ----------
    @Column(name = "CustomerRef", length = 20)
    private String customerRef;

    @Column(name = "AccountRef", length = 20)
    private String accountRef;

    // ---------- Manual review ----------
    @Column(name = "ReviewedByRef", length = 20)
    private String reviewedByRef;

    @Column(name = "ReviewedDate")
    private LocalDateTime reviewedDate;

    @Column(name = "RejectionReason", length = 300)
    private String rejectionReason;

    // ---------- Dates ----------
    @Column(name = "CreatedDate", nullable = false, insertable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private LocalDateTime createdDate;

    @Column(name = "UpdatedDate", nullable = false, insertable = false)
    @Setter(AccessLevel.NONE)
    private LocalDateTime updatedDate;

    @Column(name = "SubmittedDate")
    private LocalDateTime submittedDate;

    @Column(name = "CompletedDate")
    private LocalDateTime completedDate;

    @Column(name = "ExpiresAt", nullable = false, insertable = false , updatable = false)
    private LocalDateTime expiresAt;

    // ---------- Status history (option D) ----------
    @OneToMany(mappedBy = "application", cascade = {CascadeType.PERSIST , CascadeType.MERGE})
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private List<ApplicationStatusHistory> statusHistory = new ArrayList<>();

    // =====================================================================
    // Factory: the only way to start a new application
    // =====================================================================
    public static OnboardingApplication startNew(byte[] accessTokenHash) {
        OnboardingApplication application = new OnboardingApplication();
        application.accessTokenHash = accessTokenHash;
        application.currentStep = OnboardingStep.EMAIL_VERIFICATION;
        application.changeStatus(ApplicationStatus.DRAFT, "Applicant", "Personal data saved (step 1)");
        return application;
    }

    // =====================================================================
    // The only way to change the status: it always writes a history row
    // =====================================================================
    public void changeStatus(ApplicationStatus newStatus, String changedBy, String notes) {
        if (newStatus == null) {
            throw new IllegalArgumentException("New status is required");
        }
        ApplicationStatus oldStatus = this.status;
        this.status = newStatus;
        this.statusHistory.add(
                ApplicationStatusHistory.of(this, oldStatus, newStatus, changedBy, notes));
    }

    // Step 4: Submit → official number, consent, date, then PENDING_REVIEW
    public void submit(String applicationRef, String privacyNoticeVersion, LocalDateTime now) {
        this.applicationRef = applicationRef;
        this.termsAcceptedAt = now;
        this.privacyNoticeVersion = privacyNoticeVersion;
        this.marketingConsent = false;
        this.submittedDate = now;
        this.currentStep = OnboardingStep.REVIEW;

        changeStatus(ApplicationStatus.PENDING_REVIEW,
                "Applicant",
                "Privacy policy accepted (version " + privacyNoticeVersion
                        + ") and application " + applicationRef + " submitted"
        );
    }

    public List<ApplicationStatusHistory> getStatusHistory() {
        return Collections.unmodifiableList(statusHistory);
    }

    // Email changed → the old OTP and the old verification are no longer valid.
    // otpSentAt and otpResendCount are kept on purpose: changing the email must not
    // skip the resend cooldown or the resend limit (stops email bombing).
    public void resetEmailVerification() {
        this.otpHash = null;
        this.otpExpiresAt = null;
        this.otpAttempts = 0;
        this.emailVerifiedAt = null;
    }

    // =====================================================================
    // Step 2: email OTP
    // =====================================================================

    // Save a new code (first send OR resend). Only the hash is stored.
    public void issueOtp(byte[] newOtpHash, LocalDateTime now, Duration validFor) {
        if (this.otpSentAt != null) {
            this.otpResendCount = (short) (this.otpResendCount + 1);   // it is a resend
        }
        this.otpHash = newOtpHash;
        this.otpExpiresAt = now.plus(validFor);
        this.otpAttempts = 0;                                          // new code → new attempts
        this.otpSentAt = now;

        if (this.status != ApplicationStatus.EMAIL_PENDING_VERIFICATION) {
            changeStatus(ApplicationStatus.EMAIL_PENDING_VERIFICATION,
                    "Applicant", "Verification code sent (step 2)");
        }
        this.currentStep = OnboardingStep.EMAIL_VERIFICATION;
    }

    // Wrong code typed
    public void recordFailedOtpAttempt() {
        this.otpAttempts = (short) (this.otpAttempts + 1);
    }

    // Correct code typed
    public void markEmailVerified(LocalDateTime now) {
        this.emailVerifiedAt = now;
        this.otpHash = null;          // a used code can never be used again
        this.otpExpiresAt = null;
        this.otpAttempts = 0;
        changeStatus(ApplicationStatus.EMAIL_VERIFIED, "Applicant", "Email verified (step 2)");
        this.currentStep = OnboardingStep.IDENTITY_VERIFICATION;
    }

    // ---------- Checks (no changes, only answers) ----------

    public boolean isEmailVerified() {
        return this.emailVerifiedAt != null;
    }

    public boolean hasActiveOtp() {
        return this.otpHash != null && this.otpExpiresAt != null;
    }

    public boolean isOtpExpired(LocalDateTime now) {
        return this.otpExpiresAt == null || now.isAfter(this.otpExpiresAt);
    }

    public boolean hasReachedMaxOtpAttempts(int maxAttempts) {
        return this.otpAttempts >= maxAttempts;
    }

    public int remainingOtpAttempts(int maxAttempts) {
        return Math.max(0, maxAttempts - this.otpAttempts);
    }

    // "Resend code in 1:00": when the next send is allowed
    public LocalDateTime nextResendAllowedAt(Duration cooldown) {
        return this.otpSentAt == null ? null : this.otpSentAt.plus(cooldown);
    }

    public boolean isResendCooldownOver(LocalDateTime now, Duration cooldown) {
        LocalDateTime allowedAt = nextResendAllowedAt(cooldown);
        return allowedAt == null || !now.isBefore(allowedAt);
    }

    public boolean hasReachedMaxResends(int maxResends) {
        return this.otpResendCount >= maxResends;
    }

    // ---------- Resume application OTP ----------

    public void issueResumeOtp(byte[] newOtpHash, LocalDateTime now, Duration validFor) {
        if (this.resumeOtpSentAt != null) {
            this.resumeOtpResendCount = (short) (this.resumeOtpResendCount + 1);
        }

        this.resumeOtpHash = newOtpHash;
        this.resumeOtpExpiresAt = now.plus(validFor);
        this.resumeOtpAttempts = 0;
        this.resumeOtpSentAt = now;
    }

    public void recordFailedResumeOtpAttempt() {
        this.resumeOtpAttempts = (short) (this.resumeOtpAttempts + 1);
    }

    public void clearResumeOtp() {
        this.resumeOtpHash = null;
        this.resumeOtpExpiresAt = null;
        this.resumeOtpAttempts = 0;
    }

    public boolean hasActiveResumeOtp() {
        return this.resumeOtpHash != null && this.resumeOtpExpiresAt != null;
    }

    public boolean isResumeOtpExpired(LocalDateTime now) {
        return this.resumeOtpExpiresAt == null || now.isAfter(this.resumeOtpExpiresAt);
    }

    public boolean hasReachedMaxResumeOtpAttempts(int maxAttempts) {
        return this.resumeOtpAttempts >= maxAttempts;
    }

    public boolean hasReachedMaxResumeOtpResends(int maxResends) {
        return this.resumeOtpResendCount >= maxResends;
    }

    public LocalDateTime nextResumeOtpAllowedAt(Duration cooldown) {
        return this.resumeOtpSentAt == null
                ? null
                : this.resumeOtpSentAt.plus(cooldown);
    }

    public boolean isResumeOtpResendCooldownOver(LocalDateTime now, Duration cooldown) {
        LocalDateTime allowedAt = nextResumeOtpAllowedAt(cooldown);
        return allowedAt == null || !now.isBefore(allowedAt);
    }

    // =====================================================================
    // JPA lifecycle: fill defaults because Hibernate does not use DB defaults
    // =====================================================================
    @PrePersist
    void onCreate() {
        if (journeyKey == null)       journeyKey = UUID.randomUUID();
        if (status == null)           status = ApplicationStatus.DRAFT;
        if (currentStep == null)      currentStep = OnboardingStep.PERSONAL_DETAILS;
        if (marketingConsent == null) marketingConsent = false;
        if (otpAttempts == null)      otpAttempts = 0;
        if (otpResendCount == null)   otpResendCount = 0;
        if (resumeOtpAttempts == null) resumeOtpAttempts = 0;
        if (resumeOtpResendCount == null) resumeOtpResendCount = 0;
    }

    @PreUpdate
    void onUpdate() {
        updatedDate = LocalDateTime.now();
    }


}