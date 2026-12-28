package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.repository;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.entity.ResumeEmailOutboxMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeEmailOutboxRepository
        extends JpaRepository<ResumeEmailOutboxMessage, Long> {
}