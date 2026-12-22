package com.bank.onboarding.onboardingservice.features.accountopening.repository;

import com.bank.onboarding.onboardingservice.features.accountopening.entity.IdentityVerificationImage;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.IdentityImageType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdentityVerificationImageRepository extends JpaRepository<IdentityVerificationImage, Integer> {

    boolean existsByVerification_VerificationIdAndImageType(Integer verificationId, IdentityImageType imageType);

    long countByVerification_VerificationId(Integer verificationId);
}