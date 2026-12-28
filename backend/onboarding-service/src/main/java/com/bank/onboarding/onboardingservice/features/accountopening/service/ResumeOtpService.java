package com.bank.onboarding.onboardingservice.features.accountopening.service;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.OtpProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.message.ResumeEmailPayload;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.entity.ResumeEmailOutboxMessage;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.repository.ResumeEmailOutboxRepository;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.OtpCodeService;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.ResumeEmailPayloadCodec;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ResumeApplicationResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.OnboardingApplicationRepository;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class ResumeOtpService {

    private static final Set<ApplicationStatus> RESUMABLE_STATUSES = EnumSet.of(
            ApplicationStatus.DRAFT,
            ApplicationStatus.EMAIL_PENDING_VERIFICATION,
            ApplicationStatus.EMAIL_VERIFIED,
            ApplicationStatus.VERIFICATION_PENDING,
            ApplicationStatus.VERIFIED,
            ApplicationStatus.VERIFICATION_FAILED
    );

    private final OnboardingApplicationRepository applicationRepository;
    private final OtpCodeService otpCodeService;
    private final OtpProperties otpProperties;
    private final ResumeEmailPayloadCodec payloadCodec;
    private final ResumeEmailOutboxRepository outboxRepository;
    private final AccessTokenService accessTokenService;

    public void requestCode(String nationalId) {
        applicationRepository
                .findFirstByIdNumberAndStatusIn(nationalId.trim(), RESUMABLE_STATUSES)
                .ifPresent(application -> sendCodeIfAllowed(application));
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public ResumeApplicationResponse verifyCode(String nationalId, String code) {
        OnboardingApplication application = applicationRepository
                .findFirstByIdNumberAndStatusIn(nationalId.trim(), RESUMABLE_STATUSES)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESUME_OTP_INVALID));

        LocalDateTime now = LocalDateTime.now();
        if (!application.hasActiveResumeOtp()
                || application.isResumeOtpExpired(now)
                || application.hasReachedMaxResumeOtpAttempts(otpProperties.maxAttempts())) {
            throw new BusinessException(ErrorCode.RESUME_OTP_INVALID);
        }

        if (!otpCodeService.matches(code, application.getJourneyKey(), application.getResumeOtpHash())) {
            application.recordFailedResumeOtpAttempt();
            applicationRepository.saveAndFlush(application);
            throw new BusinessException(ErrorCode.RESUME_OTP_INVALID);
        }

        String accessToken = accessTokenService.generateToken();
        application.setAccessTokenHash(accessTokenService.hash(accessToken));
        application.clearResumeOtp();
        applicationRepository.saveAndFlush(application);

        return new ResumeApplicationResponse(
                application.getJourneyKey(),
                accessToken,
                application.getStatus().getDbValue(),
                application.getCurrentStep().getStepNumber()
        );
    }

    private void sendCodeIfAllowed(OnboardingApplication application) {
        LocalDateTime now = LocalDateTime.now();

        if (application.hasReachedMaxResumeOtpResends(otpProperties.maxResends())
                || !application.isResumeOtpResendCooldownOver(
                now,
                otpProperties.resendCooldown())) {
            return;
        }

        String code = otpCodeService.generateCode();
        byte[] codeHash = otpCodeService.hash(code, application.getJourneyKey());
        byte[] encryptedPayload = payloadCodec.encode(new ResumeEmailPayload(
                application.getEmail(),
                application.getFirstName(),
                code,
                otpProperties.expiry().getSeconds()
        ));

        application.issueResumeOtp(codeHash, now, otpProperties.expiry());
        applicationRepository.saveAndFlush(application);
        outboxRepository.save(ResumeEmailOutboxMessage.create(encryptedPayload, now));
    }
}