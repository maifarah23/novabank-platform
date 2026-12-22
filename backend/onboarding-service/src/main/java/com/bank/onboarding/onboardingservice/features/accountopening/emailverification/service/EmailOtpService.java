package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service;

import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationProgressResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.OtpProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.response.OtpSentResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import com.bank.onboarding.onboardingservice.features.accountopening.mapper.ApplicationMapper;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.OnboardingApplicationRepository;
import com.bank.onboarding.onboardingservice.features.accountopening.service.AccessTokenService;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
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
public class EmailOtpService {

    // A code can be sent only before the email is verified
    private static final Set<ApplicationStatus> OTP_ALLOWED_STATUSES = EnumSet.of(
            ApplicationStatus.DRAFT,
            ApplicationStatus.EMAIL_PENDING_VERIFICATION
    );

    private final OnboardingApplicationRepository applicationRepository;
    private final AccessTokenService accessTokenService;
    private final ApplicationMapper applicationMapper;
    private final OtpCodeService otpCodeService;
    private final OtpEmailSender otpEmailSender;
    private final OtpProperties otpProperties;

    // =====================================================================
    // SEND (used by Step 1 "Continue" and by Resend)
    // The application must already be saved (it needs its journeyKey).
    // =====================================================================
    public OtpSentResponse issueAndSend(OnboardingApplication application) {
        if ( application.isEmailVerified() ||
                !OTP_ALLOWED_STATUSES.contains(application.getStatus())
        ) {
            throw new BusinessException(ErrorCode.OTP_SEND_NOT_ALLOWED);
        }

        LocalDateTime now = LocalDateTime.now();

        // 60013: less than 60 seconds since the last code
        if (!application.isResendCooldownOver(
                now, otpProperties.resendCooldown())
        ) {
            throw new BusinessException(ErrorCode.OTP_RESEND_TOO_SOON);
        }

        // 60018: too many resends
        if (application.hasReachedMaxResends(
                otpProperties.maxResends())
        ) {
            throw new BusinessException(ErrorCode.OTP_RESEND_LIMIT_REACHED);
        }

        String code = otpCodeService.generateCode();
        byte[] codeHash = otpCodeService.hash(code, application.getJourneyKey());
        application.issueOtp(codeHash, now, otpProperties.expiry());
        applicationRepository.saveAndFlush(application);

        // Last step: if Gmail fails → 50301 → the whole transaction rolls back
        otpEmailSender.sendOtp(application.getEmail(), application.getFirstName(),
                code, otpProperties.expiry());

        return toOtpSentResponse(application, now);
    }

    // =====================================================================
    // RESEND  (page 2 → "Resend code")
    // =====================================================================
    public OtpSentResponse resend(UUID journeyKey, String accessToken) {
        OnboardingApplication application = loadForUpdate(journeyKey, accessToken);
        return issueAndSend(application);
    }

    // =====================================================================
    // VERIFY  (page 2 → "Verify email")
    // noRollbackFor: a wrong code throws 60017, but the +1 attempt MUST be saved
    // =====================================================================
    @Transactional(noRollbackFor = BusinessException.class)
    public ApplicationProgressResponse verify(UUID journeyKey, String accessToken, String code) {
        OnboardingApplication application = loadForUpdate(journeyKey, accessToken);

        // Double click on "Verify" → same success answer, no error
        if (application.isEmailVerified()) {
            return applicationMapper.toProgressResponse(application, false);
        }

        // 60014: no code was sent
        if (!application.hasActiveOtp()) {
            throw new BusinessException(ErrorCode.OTP_NOT_FOUND);
        }

        LocalDateTime now = LocalDateTime.now();
        int maxAttempts = otpProperties.maxAttempts();

        // 60015: older than 10 minutes, or 5 wrong tries already
        if (application.isOtpExpired(now) || application.hasReachedMaxOtpAttempts(maxAttempts)) {
            throw new BusinessException(ErrorCode.OTP_EXPIRED_OR_LOCKED);
        }

        // 60017: wrong code → save the attempt, then tell how many are left
        if (!otpCodeService.matches(code, application.getJourneyKey(), application.getOtpHash())) {
            application.recordFailedOtpAttempt();
            applicationRepository.saveAndFlush(application);

            int remaining = application.remainingOtpAttempts(maxAttempts);
            String message = remaining > 0
                    ? "The verification code is incorrect. " + remaining + " attempt(s) left"
                    : "The verification code is incorrect. No attempts left; please request a new code";
            throw new BusinessException(ErrorCode.OTP_INVALID, message);
        }

        // Correct code
        application.markEmailVerified(now);
        applicationRepository.saveAndFlush(application);
        return applicationMapper.toProgressResponse(application, false);
    }

    // ---------- Helpers ----------

    // 60003: wrong key OR wrong token → same error (same rule as Step 1)
    private OnboardingApplication loadForUpdate(UUID journeyKey, String accessToken) {
        return applicationRepository.findByJourneyKeyForUpdate(journeyKey)
                .filter(app -> accessTokenService.matches(accessToken, app.getAccessTokenHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));
    }

    private OtpSentResponse toOtpSentResponse(OnboardingApplication application, LocalDateTime now) {
        return new OtpSentResponse(
                application.getJourneyKey(),
                application.getStatus().getDbValue(),
                application.getCurrentStep().getStepNumber(),
                secondsUntil(now, application.getOtpExpiresAt()),
                secondsUntil(now, application.nextResendAllowedAt(otpProperties.resendCooldown())),
                Math.max(0, otpProperties.maxResends() - application.getOtpResendCount())
        );
    }

    private long secondsUntil(LocalDateTime now, LocalDateTime target) {
        return target == null ? 0 : Math.max(0, Duration.between(now, target).getSeconds());
    }
}