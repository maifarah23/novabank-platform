package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
public class ResumeEmailOutboxClaimRepository {

    private static final String CLAIM_NEXT_SQL = """
            ;WITH next_message AS (
                SELECT TOP (1) OutboxID
                FROM dbo.ResumeEmailOutbox WITH (UPDLOCK, READPAST, ROWLOCK)
                WHERE
                    (Status = 'Pending' AND AvailableAt <= SYSDATETIME())
                    OR
                    (Status = 'Processing'
                        AND (LockedUntil IS NULL OR LockedUntil <= SYSDATETIME()))
                ORDER BY AvailableAt ASC, OutboxID ASC
            )
            UPDATE outbox
            SET Status = 'Processing',
                AttemptCount = AttemptCount + 1,
                LockedUntil = DATEADD(SECOND, ?, SYSDATETIME())
            OUTPUT inserted.OutboxID, inserted.EncryptedBody, inserted.AttemptCount
            FROM dbo.ResumeEmailOutbox AS outbox
            INNER JOIN next_message
                ON next_message.OutboxID = outbox.OutboxID
            """;

    private final JdbcTemplate jdbcTemplate;

    public ResumeEmailOutboxClaimRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Optional<ClaimedMessage> claimNext(Duration leaseDuration) {
        Objects.requireNonNull(leaseDuration, "Lease duration is required");

        long leaseSeconds = leaseDuration.toSeconds();
        if (leaseSeconds < 1) {
            throw new IllegalArgumentException("Lease duration must be at least one second");
        }

        List<ClaimedMessage> messages = jdbcTemplate.query(
                CLAIM_NEXT_SQL,
                (resultSet, rowNumber) -> new ClaimedMessage(
                        resultSet.getLong("OutboxID"),
                        resultSet.getBytes("EncryptedBody"),
                        resultSet.getInt("AttemptCount")
                ),
                Math.toIntExact(leaseSeconds)
        );

        return messages.stream().findFirst();
    }

    public void markSent(ClaimedMessage message) {
        Objects.requireNonNull(message, "Claimed message is required");

        int updated = jdbcTemplate.update("""
            UPDATE dbo.ResumeEmailOutbox
            SET Status = 'Sent',
                SentAt = SYSDATETIME(),
                LockedUntil = NULL,
                LastError = NULL
            WHERE OutboxID = ?
              AND Status = 'Processing'
              AND AttemptCount = ?
            """,
                message.outboxId(),
                message.attemptCount()
        );

        requireOneRowUpdated(updated);
    }

    public void retryOrDeadLetter(
            ClaimedMessage message,
            int maxAttempts,
            Duration retryDelay,
            String safeErrorCode
    ) {
        Objects.requireNonNull(message, "Claimed message is required");
        Objects.requireNonNull(retryDelay, "Retry delay is required");
        validateErrorCode(safeErrorCode);

        long delaySeconds = retryDelay.toSeconds();
        if (maxAttempts < 1 || delaySeconds < 1) {
            throw new IllegalArgumentException("Retry settings must be positive");
        }

        int updated = jdbcTemplate.update("""
            UPDATE dbo.ResumeEmailOutbox
            SET Status = CASE
                    WHEN AttemptCount >= ? THEN 'DeadLetter'
                    ELSE 'Pending'
                END,
                AvailableAt = CASE
                    WHEN AttemptCount >= ? THEN AvailableAt
                    ELSE DATEADD(SECOND, ?, SYSDATETIME())
                END,
                LockedUntil = NULL,
                LastError = ?
            WHERE OutboxID = ?
              AND Status = 'Processing'
              AND AttemptCount = ?
            """,
                maxAttempts,
                maxAttempts,
                Math.toIntExact(delaySeconds),
                safeErrorCode,
                message.outboxId(),
                message.attemptCount()
        );

        requireOneRowUpdated(updated);
    }

    public void deadLetter(ClaimedMessage message, String safeErrorCode) {
        Objects.requireNonNull(message, "Claimed message is required");
        validateErrorCode(safeErrorCode);

        int updated = jdbcTemplate.update("""
            UPDATE dbo.ResumeEmailOutbox
            SET Status = 'DeadLetter',
                LockedUntil = NULL,
                LastError = ?
            WHERE OutboxID = ?
              AND Status = 'Processing'
              AND AttemptCount = ?
            """,
                safeErrorCode,
                message.outboxId(),
                message.attemptCount()
        );

        requireOneRowUpdated(updated);
    }

    private void validateErrorCode(String errorCode) {
        if (errorCode == null || errorCode.isBlank() || errorCode.length() > 500) {
            throw new IllegalArgumentException("A short error code is required");
        }
    }

    private void requireOneRowUpdated(int updatedRows) {
        if (updatedRows != 1) {
            throw new IllegalStateException("The outbox message is no longer owned by this worker");
        }
    }
    public record ClaimedMessage(
            long outboxId,
            byte[] encryptedBody,
            int attemptCount
    ) {
    }
}