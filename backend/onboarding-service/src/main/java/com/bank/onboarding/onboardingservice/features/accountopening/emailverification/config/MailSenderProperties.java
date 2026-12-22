package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.mail")
public record MailSenderProperties (

        @NotBlank
        String from,

        @NotBlank
        String fromName
){
}
