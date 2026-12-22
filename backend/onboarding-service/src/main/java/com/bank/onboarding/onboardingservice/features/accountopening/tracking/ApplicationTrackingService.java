package com.bank.onboarding.onboardingservice.features.accountopening.tracking;

import com.bank.onboarding.onboardingservice.features.accountopening.mapper.ApplicationMapper;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.OnboardingApplicationRepository;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ApplicationTrackingService {

    private final OnboardingApplicationRepository applicationRepository;
    private final ApplicationMapper applicationMapper;
    private final ApplicationTrackingMapper trackingMapper;
    private final TrackingAttemptLimiter attemptLimiter;

    // Email link / landing page button: application number + email must match
    @Transactional(readOnly = true)
    public ApplicationTrackingResponse track(TrackApplicationRequest request, String clientKey) {
        // 60026: too many failed tries from this client
        if (attemptLimiter.isBlocked(clientKey)) {
            throw new BusinessException(ErrorCode.TOO_MANY_TRACKING_ATTEMPTS);
        }

        String applicationRef = request.applicationRef().trim().toUpperCase(Locale.ROOT);
        String email = applicationMapper.normalizeEmail(request.email());

        // 60025: wrong number, wrong email or both → same answer (never say which part)
        return applicationRepository.findByApplicationRef(applicationRef)
                .filter(application -> email.equals(application.getEmail()))
                .map(trackingMapper::toResponse)
                .orElseThrow(() -> {
                    attemptLimiter.recordFailure(clientKey);
                    return new BusinessException(ErrorCode.TRACKING_NOT_FOUND);
                });
    }
}
