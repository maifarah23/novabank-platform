
package com.bank.onboarding.onboardingservice.features.accountopening.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Objects;
import java.time.LocalDateTime;
import java.util.Set;

@Entity
@Table(name = "IdentityVerifications", schema = "dbo")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdentityVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "VerificationID")
    private Integer verificationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ApplicationID", nullable = false)
    private OnboardingApplication application;

    @Column(name = "Provider", nullable = false, length = 30)
    private String provider;

    @Column(
            name = "ProviderSessionID",
            nullable = false,
            unique = true,
            length = 64
    )
    private String providerSessionId;

    @Column(name = "ProviderDecision", nullable = false, length = 30)
    private String providerDecision;

    // Factory method: creates a new verification session record.
    public static IdentityVerification start(
            OnboardingApplication application,
            String providerSessionId,
            String providerDecision) {

        Objects.requireNonNull(application, "Application is required");

        if (providerSessionId == null || providerSessionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Provider session ID is required"
            );
        }

        if (providerDecision == null || providerDecision.isBlank()) {
            throw new IllegalArgumentException(
                    "Provider decision is required"
            );
        }

        IdentityVerification verification = new IdentityVerification();

        verification.application = application;
        verification.provider = "Didit";
        verification.providerSessionId = providerSessionId;
        verification.providerDecision = providerDecision;

        return verification;
    }

    // Save Didit's latest answer. The first final answer also sets CompletedDate.
    public void updateProviderDecision(String newDecision) {

            if (newDecision == null || newDecision.isBlank()) {
                throw new IllegalArgumentException(
                        "Provider decision is required"
                );
            }

            this.providerDecision = newDecision;

            if (isFinished() && this.completedDate == null) {
                this.completedDate = LocalDateTime.now();
            }
        }

        // True when Didit has given a final answer.
        public boolean isFinished() {
            return FINAL_DECISIONS.contains(this.providerDecision);
        }

    // Didit answers that end a session (no more changes after these).
    public static final Set<String> FINAL_DECISIONS = Set.of(
            "Approved",
            "Declined",
            "Abandoned",
            "Expired",
            "Kyc Expired"
    );

    @Column(name = "CompletedDate")
    private LocalDateTime completedDate;
}
