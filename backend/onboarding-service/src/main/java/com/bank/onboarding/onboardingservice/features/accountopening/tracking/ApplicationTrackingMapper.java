package com.bank.onboarding.onboardingservice.features.accountopening.tracking;

import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import com.bank.onboarding.onboardingservice.features.accountopening.tracking.ApplicationTrackingResponse.TimelineStep;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

import static com.bank.onboarding.onboardingservice.features.accountopening.tracking.ApplicationTrackingResponse.StepName.*;
import static com.bank.onboarding.onboardingservice.features.accountopening.tracking.ApplicationTrackingResponse.StepState.*;

@Component
public class ApplicationTrackingMapper {

    public ApplicationTrackingResponse toResponse(OnboardingApplication application) {
        TrackingStage stage = TrackingStage.from(application.getStatus());

        LocalDateTime submitted = application.getSubmittedDate();
        LocalDateTime decided = application.getReviewedDate();     // employee decision
        LocalDateTime opened = application.getCompletedDate();     // account opened

        List<TimelineStep> timeline = switch (stage) {
            case UNDER_REVIEW -> List.of(
                    new TimelineStep(SUBMITTED, DONE, submitted),
                    new TimelineStep(UNDER_REVIEW, CURRENT, submitted),
                    new TimelineStep(DECISION, UPCOMING, null),
                    new TimelineStep(ACCOUNT_OPENED, UPCOMING, null));
            case APPROVED -> List.of(
                    new TimelineStep(SUBMITTED, DONE, submitted),
                    new TimelineStep(UNDER_REVIEW, DONE, submitted),
                    new TimelineStep(DECISION, DONE, decided),
                    new TimelineStep(ACCOUNT_OPENED, CURRENT, null));
            case ACCOUNT_OPENED -> List.of(
                    new TimelineStep(SUBMITTED, DONE, submitted),
                    new TimelineStep(UNDER_REVIEW, DONE, submitted),
                    new TimelineStep(DECISION, DONE, decided),
                    new TimelineStep(ACCOUNT_OPENED, DONE, opened));
            case NOT_APPROVED -> List.of(                             // ends here, no "account opened"
                    new TimelineStep(SUBMITTED, DONE, submitted),
                    new TimelineStep(UNDER_REVIEW, DONE, submitted),
                    new TimelineStep(DECISION, FAILED, decided));
        };

        return new ApplicationTrackingResponse(
                application.getApplicationRef(),
                application.getFirstName(),
                stage,
                submitted,
                application.getUpdatedDate(),
                timeline);
    }
}
