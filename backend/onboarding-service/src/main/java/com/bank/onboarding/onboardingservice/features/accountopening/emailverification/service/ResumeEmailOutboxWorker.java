package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.dto.message.ResumeEmailPayload;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.repository.ResumeEmailOutboxClaimRepository;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Slf4j
@Component
public class ResumeEmailOutboxWorker {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration CLAIM_LEASE = Duration.ofMinutes(2);

    private final ResumeEmailOutboxClaimRepository outboxRepository;
    private final ResumeEmailPayloadCodec payloadCodec;
    private final OtpEmailSender otpEmailSender;

    public ResumeEmailOutboxWorker(
            ResumeEmailOutboxClaimRepository outboxRepository,
            ResumeEmailPayloadCodec payloadCodec,
            OtpEmailSender otpEmailSender
    ) {
        this.outboxRepository = outboxRepository;
        this.payloadCodec = payloadCodec;
        this.otpEmailSender = otpEmailSender;
    }

    @Scheduled(fixedDelayString = "${app.resume-email.worker.poll-delay-ms:5000}")
    public void processNextMessage() {
        outboxRepository.claimNext(CLAIM_LEASE).ifPresent(this::process);
    }

    private void process(ResumeEmailOutboxClaimRepository.ClaimedMessage message) {
        ResumeEmailPayload payload;

        try {
            payload = payloadCodec.decode(message.encryptedBody());
        } catch (IllegalArgumentException exception) {
            outboxRepository.deadLetter(message, "INVALID_ENCRYPTED_PAYLOAD");
            log.error("Resume email message {} has an invalid payload", message.outboxId());
            return;
        }

        if (!isValid(payload)) {
            outboxRepository.deadLetter(message, "INVALID_EMAIL_PAYLOAD");
            log.error("Resume email message {} has incomplete fields", message.outboxId());
            return;
        }

        try {
            otpEmailSender.sendOtp(
                    payload.toEmail(),
                    payload.firstName(),
                    payload.code(),
                    Duration.ofSeconds(payload.validForSeconds())
            );
        } catch (BusinessException exception) {
            outboxRepository.retryOrDeadLetter(
                    message,
                    MAX_ATTEMPTS,
                    retryDelayFor(message.attemptCount()),
                    "EMAIL_SEND_FAILED"
            );
            log.warn(
                    "Resume email message {} failed on attempt {}",
                    message.outboxId(),
                    message.attemptCount()
            );
            return;
        }

        outboxRepository.markSent(message);
        log.info("Resume email message {} sent", message.outboxId());
    }

    private boolean isValid(ResumeEmailPayload payload) {
        return payload.toEmail() != null
                && !payload.toEmail().isBlank()
                && payload.firstName() != null
                && !payload.firstName().isBlank()
                && payload.code() != null
                && !payload.code().isBlank()
                && payload.validForSeconds() > 0;
    }

    private Duration retryDelayFor(int attempt) {
        return switch (attempt) {
            case 1 -> Duration.ofSeconds(30);
            case 2 -> Duration.ofMinutes(1);
            case 3 -> Duration.ofMinutes(2);
            default -> Duration.ofMinutes(5);
        };
    }
}