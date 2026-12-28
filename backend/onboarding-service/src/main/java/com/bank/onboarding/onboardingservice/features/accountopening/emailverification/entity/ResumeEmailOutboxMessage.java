package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "ResumeEmailOutbox", schema = "dbo")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResumeEmailOutboxMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "OutboxID")
    private Long outboxId;

    @Column(name = "MessageID", nullable = false, unique = true)
    private UUID messageId;

    @Column(name = "EncryptedBody", nullable = false, columnDefinition = "varbinary(max)")
    private byte[] encryptedBody;

    @Enumerated(EnumType.STRING)
    @Column(name = "Status", nullable = false, length = 20)
    private Status status;

    @Column(name = "AttemptCount", nullable = false)
    private int attemptCount;

    @Column(name = "AvailableAt", nullable = false)
    private LocalDateTime availableAt;

    @Column(name = "LockedUntil")
    private LocalDateTime lockedUntil;

    @Column(name = "CreatedAt", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "SentAt")
    private LocalDateTime sentAt;

    @Column(name = "LastError", columnDefinition = "nvarchar(500)")
    private String lastError;

    public static ResumeEmailOutboxMessage create(
            byte[] encryptedBody,
            LocalDateTime now
    ) {
        Objects.requireNonNull(encryptedBody, "Encrypted email body is required");
        Objects.requireNonNull(now, "Creation time is required");

        ResumeEmailOutboxMessage message = new ResumeEmailOutboxMessage();
        message.messageId = UUID.randomUUID();
        message.encryptedBody = encryptedBody;
        message.status = Status.Pending;
        message.attemptCount = 0;
        message.availableAt = now;
        message.createdAt = now;
        return message;
    }

    public enum Status {
        Pending,
        Processing,
        Sent,
        DeadLetter
    }
}