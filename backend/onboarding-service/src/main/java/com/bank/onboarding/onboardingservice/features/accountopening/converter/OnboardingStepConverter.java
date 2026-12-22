package com.bank.onboarding.onboardingservice.features.accountopening.converter;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.OnboardingStep;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class OnboardingStepConverter implements AttributeConverter<OnboardingStep, Integer> {

    @Override
    public Integer convertToDatabaseColumn(OnboardingStep step) {
        return step == null ? null : step.getStepNumber();
    }

    @Override
    public OnboardingStep convertToEntityAttribute(Integer stepNumber) {
        return stepNumber == null ? null : OnboardingStep.fromStepNumber(stepNumber);
    }
}