package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.controller;

import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationProgressResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.request.VerifyOtpRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.response.OtpSentResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service.EmailOtpService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static com.bank.onboarding.onboardingservice.features.accountopening.controller.AccountOpeningController.ACCESS_TOKEN_HEADER;

@RestController
@RequestMapping("/api/v1/onboarding/applications/{journeyKey}/email-verification")
@RequiredArgsConstructor
public class EmailVerificationController {

    private final EmailOtpService emailOtpService;

    // Page 2 → "Verify email"
    @PostMapping("/verify")
    public ApplicationProgressResponse verify(
            @PathVariable UUID journeyKey,
            @RequestHeader(name = ACCESS_TOKEN_HEADER, required = false) String accessToken,
            @Valid @RequestBody VerifyOtpRequest request) {
        return emailOtpService.verify(journeyKey, accessToken, request.code());
    }

    // Page 2 → "Resend code"
    @PostMapping("/resend")
    public OtpSentResponse resend(
            @PathVariable UUID journeyKey,
            @RequestHeader(name = ACCESS_TOKEN_HEADER, required = false) String accessToken) {
        return emailOtpService.resend(journeyKey, accessToken);
    }
}