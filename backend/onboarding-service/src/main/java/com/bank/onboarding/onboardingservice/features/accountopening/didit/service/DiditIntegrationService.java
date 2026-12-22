
package com.bank.onboarding.onboardingservice.features.accountopening.didit.service;

import com.bank.onboarding.onboardingservice.features.accountopening.didit.client.DiditClient;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.config.DiditProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.request.DiditCreateSessionRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response.DiditCreateSessionResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.request.DiditExpectedDetailsRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response.DiditDecisionResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response.StartIdentityVerificationResponse;

import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.IdentityVerificationStatusResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.IdentityVerification;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.IdentityVerificationRepository;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.OnboardingApplicationRepository;
import com.bank.onboarding.onboardingservice.features.accountopening.service.AccessTokenService;

import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DiditIntegrationService {

    private static final Set<String> REUSABLE_STATUSES = Set.of(
            "Not Started",
            "In Progress",
            "Awaiting User",
            "Resubmitted"
    );

    private final DiditClient diditClient;
    private final DiditProperties diditProperties;

    private final OnboardingApplicationRepository applicationRepository;
    private final IdentityVerificationRepository verificationRepository;

    private final AccessTokenService accessTokenService;

    private final IdentityImageArchiveService imageArchiveService;


    @Transactional
    public StartIdentityVerificationResponse startVerification(
            UUID journeyKey,
            String accessToken) {

        // 1. Load application and verify ownership of this onboarding session.
        OnboardingApplication application =
                applicationRepository.findByJourneyKeyForUpdate(journeyKey)
                        .filter(app -> accessTokenService.matches(
                                accessToken,
                                app.getAccessTokenHash()
                        ))
                        .orElseThrow(() ->
                                new BusinessException(ErrorCode.APPLICATION_NOT_FOUND)
                        );


        // 2. Email verification must be completed first.
        if (!application.isEmailVerified()) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }


        // 3. Determine whether this is a new attempt or a retry.
        long attemptNumber = determineAttemptNumber(application);


        // 4. Prepare expected identity details.
        DiditExpectedDetailsRequest expectedDetails =
                new DiditExpectedDetailsRequest(
                        application.getFirstName(),
                        application.getLastName(),
                        application.getDateOfBirth(),
                        null,
                        diditProperties.idCountryCode(),
                        List.of("ID")
                );


        // 5. Prepare Didit request.
        DiditCreateSessionRequest request =
                new DiditCreateSessionRequest(
                        diditProperties.workflowId(),
                        application.getJourneyKey().toString(),
                        diditProperties.language(),
                        expectedDetails
                );


        // 6. Generate a stable idempotency key for this attempt.
        String idempotencyKey = generateIdempotencyKey(
                journeyKey,
                attemptNumber
        );


        // 7. Call the external provider.
        DiditCreateSessionResponse diditResponse =
                diditClient.createSession(request, idempotencyKey);


        // 8. Save the provider session without creating duplicates locally.
        IdentityVerification verification =
                verificationRepository.findByProviderSessionId(
                        diditResponse.sessionId()
                ).map(existing -> {

                    if (!Objects.equals(
                            existing.getApplication().getApplicationId(),
                            application.getApplicationId()
                    )) {
                        throw new IllegalStateException(
                                "Didit session is linked to another application"
                        );
                    }

                    existing.updateProviderDecision(diditResponse.status());
                    return existing;

                }).orElseGet(() ->
                        IdentityVerification.start(
                                application,
                                diditResponse.sessionId(),
                                diditResponse.status()
                        )
                );

        verificationRepository.saveAndFlush(verification);


        // 9. Update the internal application status.
        if (application.getStatus() != ApplicationStatus.VERIFICATION_PENDING) {

            application.changeStatus(
                    ApplicationStatus.VERIFICATION_PENDING,
                    "System",
                    "Didit identity verification session created"
            );

            applicationRepository.saveAndFlush(application);
        }


        // 10. Return only what the React application needs.
        return new StartIdentityVerificationResponse(
                diditResponse.sessionId(),
                diditResponse.url(),
                diditResponse.status()
        );
    }

    @Transactional
    public IdentityVerificationStatusResponse checkStatus(
            UUID journeyKey,
            String accessToken) {

        // 1. Load application and verify ownership of this onboarding session.
        OnboardingApplication application =
                applicationRepository.findByJourneyKeyForUpdate(journeyKey)
                        .filter(app -> accessTokenService.matches(
                                accessToken,
                                app.getAccessTokenHash()
                        ))
                        .orElseThrow(() ->
                                new BusinessException(ErrorCode.APPLICATION_NOT_FOUND)
                        );


        // 2. Take the latest Didit session of this application.
        IdentityVerification verification = verificationRepository
                .findTopByApplication_ApplicationIdOrderByVerificationIdDesc(
                        application.getApplicationId()
                )
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.IDENTITY_VERIFICATION_NOT_STARTED)
                );


//        // 3. Ask Didit only while the session is still open.
//        if (!verification.isFinished()) {
//
//            DiditDecisionResponse decision;
//
//            try {
//                decision = diditClient.getDecision(
//                        verification.getProviderSessionId()
//                );
//            } catch (RestClientException ex) {
//                throw new BusinessException(ErrorCode.IDENTITY_PROVIDER_UNAVAILABLE);
//            }
//
//            verification.updateProviderDecision(decision.status());
//        }

        // 3. Ask Didit only while the session is still open.
        if (!verification.isFinished()) {
            DiditDecisionResponse decision;
            try {
                decision = diditClient.getDecision(
                        verification.getProviderSessionId()
                );
            } catch (RestClientException ex) {
                throw new BusinessException(ErrorCode.IDENTITY_PROVIDER_UNAVAILABLE);
            }

            verification.updateProviderDecision(decision.status());
            // Didit's links expire: save the images as soon as the answer is final.
            if (verification.isFinished()) {
                imageArchiveService.archiveMissingImages(application, verification, decision);
            }

        } else if (imageArchiveService.isMissingImages(verification)) {
            // Final already, but some images failed before: ask again for fresh links.
            try {
                DiditDecisionResponse decision = diditClient.getDecision(
                        verification.getProviderSessionId()
                );
                imageArchiveService.archiveMissingImages(application, verification, decision);
            } catch (RestClientException ex) {
                // The result is already known; try the images again next time.
            }
        }




        // 4. Move the application when Didit has a final answer.
        applyDecisionToApplication(application, verification);


        // 5. Return only what the React application needs.
        return new IdentityVerificationStatusResponse(
                verification.getProviderSessionId(),
                verification.getProviderDecision(),
                application.getStatus().getDbValue(),
                verification.isFinished()
        );
    }


    private void applyDecisionToApplication(
            OnboardingApplication application,
            IdentityVerification verification) {

        // Only an application that is waiting for Didit can move.
        if (application.getStatus() != ApplicationStatus.VERIFICATION_PENDING
                || !verification.isFinished()) {
            return;
        }

        if ("Approved".equals(verification.getProviderDecision())) {

            application.changeStatus(
                    ApplicationStatus.VERIFIED,
                    "System",
                    "Didit identity verification approved"
            );

        } else {

            application.changeStatus(
                    ApplicationStatus.VERIFICATION_FAILED,
                    "System",
                    "Didit identity verification ended: "
                            + verification.getProviderDecision()
            );
        }
    }



    private long determineAttemptNumber(
            OnboardingApplication application) {

        long attempts = verificationRepository
                .countByApplication_ApplicationId(
                        application.getApplicationId()
                );

        if (application.getStatus() == ApplicationStatus.VERIFICATION_PENDING) {

            var latest = verificationRepository
                    .findTopByApplication_ApplicationIdOrderByVerificationIdDesc(
                            application.getApplicationId()
                    );

            if (latest.isEmpty()) {
                return attempts + 1;
            }

            if (!REUSABLE_STATUSES.contains(
                    latest.get().getProviderDecision()
            )) {
                throw new BusinessException(ErrorCode.IDENTITY_VERIFICATION_IN_PROGRESS);
            }

            // Reuse the same attempt key.
            return Math.max(1, attempts);
        }

        if (application.getStatus() == ApplicationStatus.EMAIL_VERIFIED
                || application.getStatus() == ApplicationStatus.VERIFICATION_FAILED) {

            // A new attempt is needed.
            return attempts + 1;
        }

        throw new BusinessException(ErrorCode.IDENTITY_VERIFICATION_NOT_ALLOWED);
    }


    private String generateIdempotencyKey(
            UUID journeyKey,
            long attemptNumber) {

        String operation =
                "NOVABANK:DIDIT:SESSION:"
                        + journeyKey
                        + ":"
                        + attemptNumber;

        return UUID.nameUUIDFromBytes(
                operation.getBytes(StandardCharsets.UTF_8)
        ).toString();
    }
}
