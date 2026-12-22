package com.bank.onboarding.onboardingservice.features.accountopening.converter;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class ApplicationStatusConverter implements AttributeConverter<ApplicationStatus, String> {

    @Override
    public String convertToDatabaseColumn(ApplicationStatus status) {
        return status == null ? null : status.getDbValue();
    }

    @Override
    public ApplicationStatus convertToEntityAttribute(String dbValue) {
        return dbValue == null ? null : ApplicationStatus.fromDbValue(dbValue);
    }
}