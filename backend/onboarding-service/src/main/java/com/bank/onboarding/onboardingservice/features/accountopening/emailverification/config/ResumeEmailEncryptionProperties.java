package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.resume-email.encryption")
public record ResumeEmailEncryptionProperties(
        @NotBlank String keyBase64
) {
}