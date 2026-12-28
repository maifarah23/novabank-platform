package com.bank.onboarding.onboardingservice.features.accountopening.repository;

import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.ApplicationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface OnboardingApplicationRepository extends JpaRepository<OnboardingApplication, Integer> {

    // Duplicate check (error 60002): is there an active application with this National ID?
    boolean existsByIdNumberAndStatusIn(String idNumber , Collection<ApplicationStatus> statuses);

    // Same check, but ignores the current application (used when the user edits step 1)
     boolean existsByIdNumberAndStatusInAndApplicationIdNot(String idNumber,
                                                           Collection<ApplicationStatus> statuses,
                                                           Integer applicationId);

    // Read only (e.g. GET application status)
    Optional<OnboardingApplication> findByJourneyKey(UUID journeyKey);

    // Read + lock the row until the transaction ends (replaces WITH (UPDLOCK))
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM OnboardingApplication a WHERE a.journeyKey = :journeyKey")
    Optional<OnboardingApplication> findByJourneyKeyForUpdate(@Param("journeyKey") UUID journeyKey);


    // Next number from the DB sequence (starts at 100001) → used as APP-100001
    @Query(value = "SELECT NEXT VALUE FOR dbo.ApplicationRefSeq", nativeQuery = true)
    Number nextApplicationRefNumber();

    // Tracking by application number (number + email lookup)
    Optional<OnboardingApplication> findByApplicationRef(String applicationRef);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OnboardingApplication> findFirstByIdNumberAndStatusIn(
            String idNumber,
            Collection<ApplicationStatus> statuses
    );
}
