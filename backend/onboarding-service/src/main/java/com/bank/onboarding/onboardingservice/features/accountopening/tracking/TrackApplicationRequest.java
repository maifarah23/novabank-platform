package com.bank.onboarding.onboardingservice.features.accountopening.tracking;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// POST /applications/track: application number + email (in the body, never in the URL)
public record TrackApplicationRequest(

        @NotBlank(message = "Application number is required")
        @Pattern(regexp = "^\\s*(?i)APP-\\d{6,10}\\s*$",
                message = "Enter a valid application number, for example APP-100002")
        String applicationRef,

        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 100, message = "Email must be at most 100 characters")
        String email
) {
}
