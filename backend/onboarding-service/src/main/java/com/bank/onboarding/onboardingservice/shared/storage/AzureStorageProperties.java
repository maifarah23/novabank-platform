package com.bank.onboarding.onboardingservice.shared.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@ConfigurationProperties(prefix = "azure.storage")
public record AzureStorageProperties(String connectionString, String containerName) {
    public boolean isConfigured() {
        return connectionString != null && !connectionString.isBlank();
    }
}
