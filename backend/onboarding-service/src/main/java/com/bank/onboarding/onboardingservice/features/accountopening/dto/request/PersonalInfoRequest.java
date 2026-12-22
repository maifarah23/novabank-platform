package com.bank.onboarding.onboardingservice.features.accountopening.dto.request;

import com.bank.onboarding.onboardingservice.features.accountopening.validation.EgyptianNationalId;
import com.bank.onboarding.onboardingservice.features.accountopening.validation.EgyptianNationalIdValidator;
import com.bank.onboarding.onboardingservice.features.accountopening.validation.MinimumAge;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record PersonalInfoRequest(

        @NotBlank(message = "First name is required")
        @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
        @Pattern(regexp = "^[\\p{L}][\\p{L} '\\-]*$", message = "First name contains invalid characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
        @Pattern(regexp = "^[\\p{L}][\\p{L} '\\-]*$", message = "Last name contains invalid characters")
        String lastName,

        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        @MinimumAge(21)
        LocalDate birthDate,

//        @NotBlank(message = "Nationality is required")
//        @Pattern(regexp = "^EG$", message = "Only Egyptian nationality is supported")
//        String nationalityCode,

        @NotBlank(message = "National ID is required")
        @EgyptianNationalId
        String nationalId,

        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = "^01[0125]\\d{8}$", message = "Please enter a valid Egyptian mobile number")
        String phone,

        @NotBlank(message = "Email is required")
        @Email(message = "Please enter a valid email address")
        @Size(max = 100, message = "Email cannot exceed 100 characters")
        String email
) {
        @AssertTrue(message = "Date of birth does not match the National ID")
        public boolean isBirthDateMatchingNationalId(){
                if (birthDate == null || nationalId == null) {
                        return true;
                }
                LocalDate fromId = EgyptianNationalIdValidator.extractBirthDate(nationalId);
                return fromId == null || fromId.equals(birthDate);
        }
}