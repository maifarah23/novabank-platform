package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config;

import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.otp")
public record OtpProperties(
        @Min(4) @Max(8)
        int length,                 // app.otp.length=6

        @NotNull
        Duration expiry,            // app.otp.expiry=10m

        @NotNull
        Duration resendCooldown,    // app.otp.resend-cooldown=60s

        @Min(1)
        int maxAttempts,            // app.otp.max-attempts=5

        @Min(0)
        int maxResends,             // app.otp.max-resends=5

        @NotBlank
        @Size(min = 32)
        String hmacSecret
) {
}
