
package com.bank.onboarding.onboardingservice.features.accountopening.didit.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "didit")
public record DiditProperties(

        @NotBlank
        String baseUrl,

        @NotBlank
        String apiKey,

        @NotBlank
        String workflowId,
        @NotBlank
        String idCountryCode,

        @NotBlank
        String language

) {
}
