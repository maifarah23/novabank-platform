package com.bank.onboarding.onboardingservice.features.accountopening.service;

import com.bank.onboarding.onboardingservice.features.accountopening.config.PrivacyNoticeProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.request.PersonalInfoRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.request.SubmitApplicationRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationCreatedResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationDetailsResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationProgressResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.SubmitApplicationResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.OtpProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.EmailOtpService;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.OnboardingStep;
import com.bank.onboarding.onboardingservice.features.accountopening.mapper.ApplicationMapper;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.OnboardingApplicationRepository;
import com.bank.onboarding.onboardingservice.features.accountopening.submission.ApplicationSubmittedEvent;
import com.bank.onboarding.onboardingservice.features.accountopening.tracking.ApplicationTrackingMapper;
import com.bank.onboarding.onboardingservice.features.accountopening.tracking.ApplicationTrackingResponse;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AccountOpeningService {

    private static final String CHANGED_BY_APPLICANT = "Applicant";

    // Step 1 can be edited only before identity verification succeeds
    private static final Set<ApplicationStatus> EDITABLE_STATUSES = EnumSet.of(
            ApplicationStatus.DRAFT,
            ApplicationStatus.EMAIL_PENDING_VERIFICATION,
            ApplicationStatus.EMAIL_VERIFIED,
            ApplicationStatus.VERIFICATION_FAILED);

    private final OnboardingApplicationRepository applicationRepository;
    private final ApplicationMapper applicationMapper;
    private final AccessTokenService accessTokenService;
    private final EmailOtpService emailOtpService;
    private final OtpProperties otpProperties;
    private final PrivacyNoticeProperties privacyNoticeProperties;
    private final ApplicationEventPublisher eventPublisher;
    private final ApplicationTrackingMapper trackingMapper;

    // CREATE  (replaces sp_CreateApplication)
    public ApplicationCreatedResponse createApplication(PersonalInfoRequest request) {
        String idNumber = request.nationalId().trim();

        // 60002: one open application per National ID
        if (applicationRepository.existsByIdNumberAndStatusIn(idNumber, ApplicationStatus.ACTIVE_STATUSES)) {
            throw new BusinessException(ErrorCode.DUPLICATE_OPEN_APPLICATION);
        }

        // Token: the browser gets the real one, the database gets only the hash
        String accessToken = accessTokenService.generateToken();
        byte[] accessTokenHash = accessTokenService.hash(accessToken);

        OnboardingApplication application = applicationMapper.toNewEntity(request, accessTokenHash);
        saveAndCheckDuplicate(application);
//        send the 6-digit code If Gmail fails → 50301 and the new application is rolled back
        emailOtpService.issueAndSend(application);

        return applicationMapper.toCreatedResponse(application, accessToken);
    }


    // UPDATE STEP 1  (replaces sp_UpdatePersonalInfo)

    public ApplicationProgressResponse updatePersonalInfo(UUID journeyKey,
                                                          String accessToken,
                                                          PersonalInfoRequest request) {
        // 60003: wrong key OR wrong token → same error (don't tell attackers which one)
        OnboardingApplication application = applicationRepository.findByJourneyKeyForUpdate(journeyKey)
                .filter(app -> accessTokenService.matches(accessToken, app.getAccessTokenHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));

        // 60004: data is locked after identity verification
        ApplicationStatus oldStatus = application.getStatus();
        if (!EDITABLE_STATUSES.contains(oldStatus)) {
            throw new BusinessException(ErrorCode.PERSONAL_INFO_NOT_EDITABLE);
        }

        // 60002: new ID number must not belong to ANOTHER open application
        String newIdNumber = request.nationalId().trim();
        if (!newIdNumber.equals(application.getIdNumber())
                && applicationRepository.existsByIdNumberAndStatusInAndApplicationIdNot(
                newIdNumber, ApplicationStatus.ACTIVE_STATUSES, application.getApplicationId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_OPEN_APPLICATION);
        }

        // Compare BEFORE copying the new data
        boolean emailChanged = !applicationMapper.normalizeEmail(request.email())
                .equals(application.getEmail());

        applicationMapper.copyPersonalInfo(request, application);

        if (emailChanged) {
            application.resetEmailVerification();
            application.setCurrentStep(OnboardingStep.EMAIL_VERIFICATION);
        }

        // Same email + already verified → stay EmailVerified, otherwise back to Draft
//        ApplicationStatus newStatus = application.getEmailVerifiedAt() != null
//                ? ApplicationStatus.EMAIL_VERIFIED
//                : ApplicationStatus.DRAFT;

        // Is there still a valid code from before? (an email change already cleared it)
        LocalDateTime now = LocalDateTime.now();
        boolean hasValidCode = application.hasActiveOtp() && !application.isOtpExpired(now);

        // Verified → EmailVerified | valid code waiting → EmailPendingVerification | else Draft
        ApplicationStatus newStatus;
        if (application.isEmailVerified()) {
            newStatus = ApplicationStatus.EMAIL_VERIFIED;
        } else if (hasValidCode) {
            newStatus = ApplicationStatus.EMAIL_PENDING_VERIFICATION;
        } else {
            newStatus = ApplicationStatus.DRAFT;
        }

        application.changeStatus(newStatus, CHANGED_BY_APPLICANT,
                emailChanged
                        ? "Personal data updated (email change requires re-verification)"
                        : "Personal data updated");

        saveAndCheckDuplicate(application);

        // Not verified and no valid code (email changed OR old code expired) → send a new one
        boolean otpSent = false;
        if (!application.isEmailVerified() && !hasValidCode) {
            emailOtpService.issueAndSend(application);
            otpSent = true;
        }
        boolean emailVerificationRequired = !application.isEmailVerified();

        return applicationMapper.toProgressResponse(application, emailVerificationRequired, otpSent);
    }

    // READ  GET /{journeyKey}: saved data + live step-2 state (no changes, no lock)
    @Transactional(readOnly = true)
    public ApplicationDetailsResponse getApplication(UUID journeyKey , String accessToken) {
        OnboardingApplication application = applicationRepository.findByJourneyKey(journeyKey)
                .filter(app-> accessTokenService.matches(accessToken, app.getAccessTokenHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));

        return applicationMapper.toDetailsResponse(
                application , buildEmailVerificationInfo(application,LocalDateTime.now())
        );
    }

    // SUBMIT  POST /{journeyKey}/submit  (replaces sp_SubmitApplication)
    public SubmitApplicationResponse submitApplication(
            UUID journeyKey,
            String accessToken,
            SubmitApplicationRequest request
    ){
        // 60003: wrong key OR wrong token → same error. Row is locked (stops double submit)
        OnboardingApplication application = applicationRepository.findByJourneyKeyForUpdate(journeyKey)
                .filter(app -> accessTokenService.matches(accessToken, app.getAccessTokenHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));

        // Already submitted (double click / refresh / retry) → same number, nothing changes
        if (application.getApplicationRef() != null) {
            return new SubmitApplicationResponse(
                    application.getApplicationRef(),
                    application.getStatus().getDbValue(),
                    application.getSubmittedDate()
            );
        }

        // 60007: only an application with a verified identity can be submitted
        if (application.getStatus() != ApplicationStatus.VERIFIED) {
            throw new BusinessException(ErrorCode.APPLICATION_NOT_READY_FOR_SUBMIT);
        }

        // 60008: the privacy notice box must be ticked
        if (!Boolean.TRUE.equals(request.termsAccepted())) {
            throw new BusinessException(ErrorCode.TERMS_NOT_ACCEPTED);
        }

        // Official number is created only here (only a really submitted application gets one)
        String  applicationRef = "APP-" + applicationRepository.nextApplicationRefNumber();

        application.submit(
                applicationRef ,
                privacyNoticeProperties.version(),
                LocalDateTime.now()
        );
        applicationRepository.save(application);

    // Email "Application received" → sent by the listener only after the commit
        eventPublisher.publishEvent(
                new ApplicationSubmittedEvent(
                        applicationRef ,
                        application.getEmail() ,
                        application.getFirstName()
                )
        );



        return new SubmitApplicationResponse(
                application.getApplicationRef(),
                application.getStatus().getDbValue(),
                application.getSubmittedDate());
    }

    // TRACKING right after Submit: GET /{journeyKey}/tracking (token, no email needed)
    @Transactional(readOnly = true)
    public ApplicationTrackingResponse getTracking(UUID journeyKey, String accessToken) {
        // 60003: wrong key OR wrong token → same error
        OnboardingApplication application = applicationRepository.findByJourneyKey(journeyKey)
                .filter(app -> accessTokenService.matches(accessToken, app.getAccessTokenHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));

        // 60024: no number yet → nothing to track
        if (application.getApplicationRef() == null) {
            throw new BusinessException(ErrorCode.APPLICATION_NOT_SUBMITTED);
        }

        return trackingMapper.toResponse(application);
    }

    // Step-2 numbers for the frontend, all computed from the DB row
    private ApplicationDetailsResponse.EmailVerificationInfo buildEmailVerificationInfo(
            OnboardingApplication application, LocalDateTime now) {

        int resendCount = application.getOtpResendCount() == null ? 0 : application.getOtpResendCount();
        int remainingResends = Math.max(0, otpProperties.maxResends() - resendCount);

        // Verified → nothing to count down
        if (application.isEmailVerified()) {
            return new ApplicationDetailsResponse.EmailVerificationInfo(true, 0, 0, remainingResends, 0);
        }

        // A code exists and is still in time → seconds left + attempts left
        boolean codeInTime = application.hasActiveOtp() && !application.isOtpExpired(now);
        long expiresInSeconds = codeInTime ? secondsUntil(now, application.getOtpExpiresAt()) : 0;
        int remainingAttempts = codeInTime
                ? application.remainingOtpAttempts(otpProperties.maxAttempts())
                : 0;
        long resendAvailableInSeconds =
                secondsUntil(now, application.nextResendAllowedAt(otpProperties.resendCooldown()));
        return new ApplicationDetailsResponse.EmailVerificationInfo(
                false, expiresInSeconds, resendAvailableInSeconds, remainingResends, remainingAttempts);
    }

    // Seconds from now until "time" (0 if null or already passed)
    private long secondsUntil(LocalDateTime now, LocalDateTime time) {
        if (time == null) return 0;
        return Math.max(0, Duration.between(now, time).toSeconds());
    }

    // Helper: save now, so a unique-index violation becomes error 60002
    private void saveAndCheckDuplicate(OnboardingApplication application) {
        try {
            applicationRepository.saveAndFlush(application);
        } catch (DataIntegrityViolationException e) {
            // Two requests with the same ID at the same moment: the DB index catches the second one
            throw new BusinessException(ErrorCode.DUPLICATE_OPEN_APPLICATION);
        }
    }
}