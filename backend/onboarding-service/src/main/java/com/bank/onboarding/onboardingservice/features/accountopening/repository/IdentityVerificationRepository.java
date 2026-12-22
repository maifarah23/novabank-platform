
package com.bank.onboarding.onboardingservice.features.accountopening.repository;

import com.bank.onboarding.onboardingservice.features.accountopening.entity.IdentityVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IdentityVerificationRepository
        extends JpaRepository<IdentityVerification, Integer> {

    Optional<IdentityVerification>
    findTopByApplication_ApplicationIdOrderByVerificationIdDesc(
            Integer applicationId
    );

    Optional<IdentityVerification> findByProviderSessionId(
            String providerSessionId
    );

    boolean existsByProviderSessionId(String providerSessionId);
    long countByApplication_ApplicationId(Integer applicationId);

}
