package com.bank.onboarding.onboardingservice.features.accountopening.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.privacy-notice")
public record PrivacyNoticeProperties(

        @NotBlank
        String version          // app.privacy-notice.version=v1
) {
}