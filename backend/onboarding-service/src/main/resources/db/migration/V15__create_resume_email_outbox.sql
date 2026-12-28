CREATE TABLE dbo.ResumeEmailOutbox (
                                       OutboxID       BIGINT IDENTITY(1,1) PRIMARY KEY,
                                       MessageID      UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID(),
                                       EncryptedBody  VARBINARY(MAX) NOT NULL,
                                       Status         VARCHAR(20) NOT NULL DEFAULT 'Pending'
                                           CHECK (Status IN ('Pending', 'Processing', 'Sent', 'DeadLetter')),
                                       AttemptCount   INT NOT NULL DEFAULT 0,
                                       AvailableAt    DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
                                       LockedUntil    DATETIME2 NULL,
                                       CreatedAt      DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
                                       SentAt         DATETIME2 NULL,
                                       LastError      NVARCHAR(500) NULL,

                                       CONSTRAINT UQ_ResumeEmailOutbox_MessageID UNIQUE (MessageID)
);
GO

CREATE INDEX IX_ResumeEmailOutbox_Ready
    ON dbo.ResumeEmailOutbox (Status, AvailableAt)
    INCLUDE (LockedUntil, AttemptCount);
GO