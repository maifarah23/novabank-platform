package com.bank.onboarding.onboardingservice.features.accountopening.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Set;

public class EgyptianNationalIdValidator implements ConstraintValidator<EgyptianNationalId, String> {

    // Governorate codes (88 = born outside Egypt)
    private static final Set<String> GOVERNORATE_CODES = Set.of(
            "01", "02", "03", "04",
            "11", "12", "13", "14", "15", "16", "17", "18", "19",
            "21", "22", "23", "24", "25", "26", "27", "28", "29",
            "31", "32", "33", "34", "35",
            "88");

    @Override
    public boolean isValid(String nationalId, ConstraintValidatorContext context) {
        if (nationalId == null) {
            return true;   // @NotBlank handles empty values
        }
        if (!nationalId.matches("^[23]\\d{13}$")) {
            return false;
        }
        if (extractBirthDate(nationalId) == null) {
            return false;
        }
        return GOVERNORATE_CODES.contains(nationalId.substring(7, 9));
    }

    // Reads the birth date inside the ID, returns null if it is not a real date
    public static LocalDate extractBirthDate(String nationalId) {
        try {
            int century = nationalId.charAt(0) == '2' ? 1900 : 2000;
            int year  = century + Integer.parseInt(nationalId.substring(1, 3));
            int month = Integer.parseInt(nationalId.substring(3, 5));
            int day   = Integer.parseInt(nationalId.substring(5, 7));
            LocalDate date = LocalDate.of(year, month, day);
            return date.isAfter(LocalDate.now()) ? null : date;
        } catch (DateTimeException | NumberFormatException | IndexOutOfBoundsException e) {
            return null;
        }
    }
}