package com.bank.onboarding.onboardingservice.features.accountopening.mapper;

import com.bank.onboarding.onboardingservice.features.accountopening.dto.request.PersonalInfoRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationCreatedResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationDetailsResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationProgressResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class ApplicationMapper {
    private static final String DEFAULT_NATIONALITY = "EG";

    // Request → Entity

    // Create: a brand-new application from Step 1 data
    public OnboardingApplication toNewEntity(PersonalInfoRequest request, byte[] accessTokenHash) {
        OnboardingApplication application = OnboardingApplication.startNew(accessTokenHash);
        copyPersonalInfo(request, application);
        return application;
    }

    // Create + Update: copy Step 1 data into the entity (one place for the rules)
    public void copyPersonalInfo(PersonalInfoRequest request, OnboardingApplication application) {
        application.setFirstName(request.firstName().trim());
        application.setLastName(request.lastName().trim());
        application.setDateOfBirth(request.birthDate());
        application.setNationalityCode(DEFAULT_NATIONALITY);
        application.setIdNumber(request.nationalId().trim());
        application.setMobile(request.phone().trim());
        application.setEmail(normalizeEmail(request.email()));
    }

    // Same email always looks the same: " Mai@Gmail.com " → "mai@gmail.com"
    public String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    // Entity → Response

    // Reply to create (the ONLY time the access token is returned)
    public ApplicationCreatedResponse toCreatedResponse(OnboardingApplication application,
                                                        String accessToken) {
        return new ApplicationCreatedResponse(
                application.getJourneyKey(),
                accessToken,
                application.getStatus().getDbValue(),
                application.getCurrentStep().getStepNumber()
        );
    }

    public ApplicationProgressResponse toProgressResponse(OnboardingApplication application,
                                                          boolean emailVerificationRequired) {
        // Used by verify: no new code is sent there
        return toProgressResponse(application, emailVerificationRequired, false);
    }

    // Used by PUT personal-info: tells the frontend if a new code was emailed

    // Reply to every update after create (no token)
    public ApplicationProgressResponse toProgressResponse(
            OnboardingApplication application,
            boolean emailVerificationRequired,
            boolean otpSent
    ){
        return new ApplicationProgressResponse(
                application.getJourneyKey(),
                application.getStatus().getDbValue(),
                application.getCurrentStep().getStepNumber(),
                emailVerificationRequired,
                otpSent
        );
    }

    public ApplicationDetailsResponse toDetailsResponse(
            OnboardingApplication application ,
            ApplicationDetailsResponse.EmailVerificationInfo emailVerification
    ){
        return new ApplicationDetailsResponse(
                application.getJourneyKey(),
                application.getApplicationRef(),
                application.getStatus().getDbValue(),
                application.getCurrentStep().getStepNumber(),
                application.getFirstName(),
                application.getLastName(),
                application.getDateOfBirth(),
                application.getNationalityCode(),
                application.getIdNumber(),
                application.getMobile(),
                application.getEmail(),
                maskEmail(application.getEmail()),
                emailVerification
        );
    }
    // "user.mail@gmail.com" → "u***@gmail.com"
    public String maskEmail(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }
}