package com.bank.onboarding.onboardingservice.features.accountopening.didit.converter;

import com.bank.onboarding.onboardingservice.features.accountopening.didit.enums.DiditDecision;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class DiditDecisionConverter implements AttributeConverter<DiditDecision, String> {

    @Override
    public String convertToDatabaseColumn(DiditDecision decision) {
        return decision == null ? null : decision.getDbValue();
    }

    @Override
    public DiditDecision convertToEntityAttribute(String dbValue) {
        return dbValue == null ? null : DiditDecision.fromDbValue(dbValue);
    }
}