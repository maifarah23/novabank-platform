package com.bank.onboarding.onboardingservice.features.accountopening.service;

import com.bank.onboarding.onboardingservice.features.accountopening.config.PrivacyNoticeProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.request.PersonalInfoRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.OtpProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.EmailOtpService;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.OtpCodeService;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.OtpEmailSender;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import com.bank.onboarding.onboardingservice.features.accountopening.mapper.ApplicationMapper;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.OnboardingApplicationRepository;
import com.bank.onboarding.onboardingservice.features.accountopening.tracking.ApplicationTrackingMapper;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Changing the email must not be a way around the OTP cooldown and resend limit
class EmailChangeOtpLimitTest {

    private static final UUID JOURNEY_KEY = UUID.randomUUID();
    private static final String TOKEN = "token";
    private static final String NEW_EMAIL = "second@example.com";

    private final OnboardingApplicationRepository repository = mock(OnboardingApplicationRepository.class);
    private final OtpEmailSender emailSender = mock(OtpEmailSender.class);
    private final OtpProperties otpProperties = new OtpProperties(
            6, Duration.ofMinutes(10), Duration.ofSeconds(60), 5, 5, "h".repeat(32));
    private final ApplicationMapper mapper = new ApplicationMapper();
    private final AccessTokenService tokens = new AccessTokenService();

    private OnboardingApplication application;
    private AccountOpeningService service;

    @BeforeEach
    void setUp() {
        application = mapper.toNewEntity(request("first@example.com"), tokens.hash(TOKEN));
        application.setOtpAttempts((short) 0);
        application.setOtpResendCount((short) 0);
        when(repository.findByJourneyKeyForUpdate(JOURNEY_KEY)).thenReturn(Optional.of(application));

        EmailOtpService emailOtpService = new EmailOtpService(repository, tokens, mapper,
                new OtpCodeService(otpProperties), emailSender, otpProperties);
        service = new AccountOpeningService(repository, mapper, tokens, emailOtpService, otpProperties,
                new PrivacyNoticeProperties("v1"), mock(ApplicationEventPublisher.class),
                mock(ApplicationTrackingMapper.class));
    }

    @Test
    void refusesAnEmailChangeDuringTheCooldown() {
        sentCode(LocalDateTime.now());

        assertRefused(ErrorCode.OTP_RESEND_TOO_SOON);
    }

    @Test
    void refusesAnEmailChangeAfterTheResendLimit() {
        sentCode(LocalDateTime.now().minusMinutes(5));
        application.setOtpResendCount((short) 5);

        assertRefused(ErrorCode.OTP_RESEND_LIMIT_REACHED);
    }

    @Test
    void sendsACodeToTheNewEmailAfterTheCooldownAndCountsIt() {
        sentCode(LocalDateTime.now().minusMinutes(5));

        service.updatePersonalInfo(JOURNEY_KEY, TOKEN, request(NEW_EMAIL));

        verify(emailSender).sendOtp(eq(NEW_EMAIL), any(), any(), any());
        assertEquals((short) 1, application.getOtpResendCount());
        assertFalse(application.isEmailVerified());
    }

    private void sentCode(LocalDateTime when) {
        application.issueOtp(new byte[32], when, otpProperties.expiry());
    }

    private void assertRefused(ErrorCode expected) {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.updatePersonalInfo(JOURNEY_KEY, TOKEN, request(NEW_EMAIL)));
        assertEquals(expected, error.getErrorCode());
        verify(emailSender, never()).sendOtp(any(), any(), any(), any());
    }

    private static PersonalInfoRequest request(String email) {
        return new PersonalInfoRequest("Test", "User", LocalDate.of(1998, 5, 14),
                "29805140100000", "01012345678", email);
    }
}
