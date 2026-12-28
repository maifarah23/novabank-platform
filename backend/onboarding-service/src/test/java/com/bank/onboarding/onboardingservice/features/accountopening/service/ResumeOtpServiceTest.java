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
import com.bank.onboarding.onboardingservice.features.accountopening.enums.OnboardingStep;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.OnboardingApplicationRepository;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;
import com.bank.onboarding.onboardingservice.features.accountopening.service.AccessTokenService;

class ResumeOtpServiceTest {

    private final OnboardingApplicationRepository applicationRepository =
            mock(OnboardingApplicationRepository.class);
    private final OtpCodeService otpCodeService = mock(OtpCodeService.class);
    private final ResumeEmailPayloadCodec payloadCodec = mock(ResumeEmailPayloadCodec.class);
    private final ResumeEmailOutboxRepository outboxRepository =
            mock(ResumeEmailOutboxRepository.class);
    private final AccessTokenService accessTokenService = mock(AccessTokenService.class);
    private final OnboardingApplication application = mock(OnboardingApplication.class);

    private final Duration expiry = Duration.ofMinutes(10);
    private final OtpProperties otpProperties = new OtpProperties(
            6,
            expiry,
            Duration.ofSeconds(60),
            5,
            5,
            "h".repeat(32)
    );

    private final ResumeOtpService service = new ResumeOtpService(
            applicationRepository,
            otpCodeService,
            otpProperties,
            payloadCodec,
            outboxRepository,
            accessTokenService
    );

    @BeforeEach
    void setUp() {
        when(applicationRepository.findFirstByIdNumberAndStatusIn(
                eq("123456789"),
                anyCollection()
        )).thenReturn(Optional.of(application));
        when(application.hasReachedMaxResumeOtpResends(5)).thenReturn(false);
        when(application.isResumeOtpResendCooldownOver(any(LocalDateTime.class), eq(otpProperties.resendCooldown())))
                .thenReturn(true);
        when(application.getJourneyKey()).thenReturn(UUID.randomUUID());
        when(application.getEmail()).thenReturn("applicant@example.com");
        when(application.getFirstName()).thenReturn("Mina");
        when(otpCodeService.generateCode()).thenReturn("123456");
        when(otpCodeService.hash(eq("123456"), any(UUID.class))).thenReturn(new byte[]{1, 2, 3});
        when(payloadCodec.encode(any(ResumeEmailPayload.class))).thenReturn(new byte[]{9, 8, 7});
    }

    @Test
    void requestCodeSavesEncryptedEmailToOutboxInPlaceOfSendingSynchronously() {
        service.requestCode(" 123456789 ");

        verify(applicationRepository).findFirstByIdNumberAndStatusIn(
                eq("123456789"),
                argThat(statuses -> !statuses.contains(ApplicationStatus.MANUAL_REVIEW))
        );

        ArgumentCaptor<ResumeEmailPayload> payloadCaptor =
                ArgumentCaptor.forClass(ResumeEmailPayload.class);
        verify(payloadCodec).encode(payloadCaptor.capture());
        assertEquals(
                new ResumeEmailPayload(
                        "applicant@example.com",
                        "Mina",
                        "123456",
                        expiry.getSeconds()
                ),
                payloadCaptor.getValue()
        );

        ArgumentCaptor<ResumeEmailOutboxMessage> messageCaptor =
                ArgumentCaptor.forClass(ResumeEmailOutboxMessage.class);
        verify(outboxRepository).save(messageCaptor.capture());
        assertArrayEquals(new byte[]{9, 8, 7}, messageCaptor.getValue().getEncryptedBody());
        verify(application).issueResumeOtp(any(byte[].class), any(LocalDateTime.class), eq(expiry));
        verify(applicationRepository).saveAndFlush(application);
    }

    @Test
    void validResumeCodeRotatesAccessTokenAndClearsTheOneTimeCode() {
        UUID journeyKey = UUID.randomUUID();
        byte[] storedHash = new byte[]{1, 2, 3};
        byte[] newTokenHash = new byte[]{4, 5, 6};
        when(application.getJourneyKey()).thenReturn(journeyKey);
        when(application.hasActiveResumeOtp()).thenReturn(true);
        when(application.isResumeOtpExpired(any(LocalDateTime.class))).thenReturn(false);
        when(application.hasReachedMaxResumeOtpAttempts(5)).thenReturn(false);
        when(application.getResumeOtpHash()).thenReturn(storedHash);
        when(application.getStatus()).thenReturn(ApplicationStatus.VERIFIED);
        when(application.getCurrentStep()).thenReturn(OnboardingStep.REVIEW);
        when(otpCodeService.matches("123456", journeyKey, storedHash)).thenReturn(true);
        when(accessTokenService.generateToken()).thenReturn("fresh-access-token");
        when(accessTokenService.hash("fresh-access-token")).thenReturn(newTokenHash);

        ResumeApplicationResponse response = service.verifyCode("123456789", "123456");

        assertEquals(journeyKey, response.journeyKey());
        assertEquals("fresh-access-token", response.accessToken());
        assertEquals(ApplicationStatus.VERIFIED.getDbValue(), response.status());
        assertEquals(OnboardingStep.REVIEW.getStepNumber(), response.currentStep());
        verify(application).setAccessTokenHash(newTokenHash);
        verify(application).clearResumeOtp();
        verify(applicationRepository).saveAndFlush(application);
    }

    @Test
    void invalidResumeCodeRecordsAttemptAndReturnsGenericError() {
        UUID journeyKey = UUID.randomUUID();
        byte[] storedHash = new byte[]{1, 2, 3};
        when(application.getJourneyKey()).thenReturn(journeyKey);
        when(application.hasActiveResumeOtp()).thenReturn(true);
        when(application.isResumeOtpExpired(any(LocalDateTime.class))).thenReturn(false);
        when(application.hasReachedMaxResumeOtpAttempts(5)).thenReturn(false);
        when(application.getResumeOtpHash()).thenReturn(storedHash);
        when(otpCodeService.matches("000000", journeyKey, storedHash)).thenReturn(false);

        BusinessException error = assertThrows(
                BusinessException.class,
                () -> service.verifyCode("123456789", "000000")
        );

        assertEquals(ErrorCode.RESUME_OTP_INVALID, error.getErrorCode());
        verify(application).recordFailedResumeOtpAttempt();
        verify(applicationRepository).saveAndFlush(application);
    }
}
