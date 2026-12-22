package com.bank.onboarding.onboardingservice.features.accountopening.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = EgyptianNationalIdValidator.class)
public @interface EgyptianNationalId {

    String message() default "Invalid Egyptian National ID";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}