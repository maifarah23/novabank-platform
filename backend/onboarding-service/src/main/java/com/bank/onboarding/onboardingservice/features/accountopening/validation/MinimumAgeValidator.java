package com.bank.onboarding.onboardingservice.features.accountopening.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;

public class MinimumAgeValidator implements ConstraintValidator<MinimumAge, LocalDate> {

    private int minimumAge;

    @Override
    public void initialize(MinimumAge annotation) {
        this.minimumAge = annotation.value();
    }

    @Override
    public boolean isValid(LocalDate birthDate, ConstraintValidatorContext context) {
        if (birthDate == null) {
            return true;   // @NotNull handles empty values
        }
        LocalDate latestAllowedBirthDate = LocalDate.now().minusYears(minimumAge);
        return !birthDate.isAfter(latestAllowedBirthDate);
    }
}