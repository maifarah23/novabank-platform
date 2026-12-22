/* ============================================================================
   3) Application status history (shows each application's journey step by step)
   ============================================================================ */
CREATE TABLE dbo.ApplicationStatusHistory (
    HistoryID      BIGINT IDENTITY(1,1) PRIMARY KEY,
    ApplicationID  INT NOT NULL,
    FromStatus     VARCHAR(30) NULL,
    ToStatus       VARCHAR(30) NOT NULL,
    ChangedBy      VARCHAR(50) NOT NULL,   -- Applicant / Provider / System / EMP-xxxx / name of the originating service
    ChangeDate     DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
    Notes          NVARCHAR(300) NULL,
    CONSTRAINT FK_ApplicationStatusHistory_Application FOREIGN KEY (ApplicationID) REFERENCES dbo.OnboardingApplications(ApplicationID)
);
GO
CREATE INDEX IX_ApplicationStatusHistory_ApplicationID ON dbo.ApplicationStatusHistory (ApplicationID);
GO

/* ============================================================================
   4) Log of incoming webhooks from the external provider
   ============================================================================ */
CREATE TABLE dbo.ExternalWebhookEvents (
    WebhookID         BIGINT IDENTITY(1,1) PRIMARY KEY,
    Provider          VARCHAR(30)   NOT NULL DEFAULT 'Didit',
    ProviderEventKey  VARCHAR(100)  NOT NULL UNIQUE,   -- idempotency key (session ID + status + sent time)
    ProviderSessionID VARCHAR(64)   NOT NULL,
    SignatureValid    BIT           NOT NULL,
    Payload           NVARCHAR(MAX) NOT NULL,
    ReceivedAt        DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    Status            VARCHAR(20)   NOT NULL DEFAULT 'Received' CHECK (Status IN ('Received','Processed','Failed','Ignored')),
    ProcessedAt       DATETIME2     NULL,
    ErrorMessage      NVARCHAR(500) NULL
);
GO
CREATE INDEX IX_ExternalWebhookEvents_Session ON dbo.ExternalWebhookEvents (ProviderSessionID);
GO

/* ============================================================================
   5) Local audit log
   ============================================================================ */
CREATE TABLE dbo.AuditLog (
    AuditID     BIGINT IDENTITY(1,1) PRIMARY KEY,
    TableName   NVARCHAR(50)  NOT NULL,
    RecordID    NVARCHAR(50)  NOT NULL,
    ActionType  VARCHAR(10)   NOT NULL CHECK (ActionType IN ('INSERT','UPDATE','DELETE')),
    ChangedBy   NVARCHAR(100) NOT NULL DEFAULT SUSER_SNAME(),
    ChangeDate  DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    OldValue    NVARCHAR(MAX) NULL,
    NewValue    NVARCHAR(MAX) NULL
);
GO

/* ============================================================================
   6) Outbox / Inbox pattern
   ============================================================================ */
CREATE TABLE dbo.OutboxEvents (
    OutboxID      BIGINT IDENTITY(1,1) PRIMARY KEY,
    EventID       UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID() UNIQUE,
    EventType     VARCHAR(50)   NOT NULL,  -- OnboardingApplicationSubmitted, IdentityVerificationRejected,
                                           -- OnboardingManualReviewRequired, OnboardingApplicationRejected
    AggregateType VARCHAR(50)   NOT NULL,
    AggregateID   VARCHAR(50)   NOT NULL,
    Payload       NVARCHAR(MAX) NOT NULL,
    OccurredAt    DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    Status        VARCHAR(20)   NOT NULL DEFAULT 'Pending' CHECK (Status IN ('Pending','Published','Failed')),
    PublishedAt   DATETIME2     NULL
);
GO
CREATE INDEX IX_OutboxEvents_Status ON dbo.OutboxEvents(Status) INCLUDE (OccurredAt);
GO

CREATE TABLE dbo.InboxEvents (
    EventID       UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
    SourceService VARCHAR(50)   NOT NULL,  -- CustomerDB, ComplianceDB, AccountDB
    EventType     VARCHAR(50)   NOT NULL,  -- CustomerRegistered, CustomerRegistrationRejected,
                                           -- CustomerScreeningCompleted, AccountOpened
    Payload       NVARCHAR(MAX) NOT NULL,
    ReceivedAt    DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    Status        VARCHAR(20)   NOT NULL DEFAULT 'Received' CHECK (Status IN ('Received','Processed','Failed')),
    ProcessedAt   DATETIME2     NULL,
    ErrorMessage  NVARCHAR(500) NULL
);
GO
CREATE INDEX IX_InboxEvents_Status ON dbo.InboxEvents(Status);
GO
