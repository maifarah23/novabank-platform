/* ============================================================================
   1) Account opening applications
   ============================================================================ */
CREATE SEQUENCE dbo.ApplicationRefSeq AS INT START WITH 100001 INCREMENT BY 1;
GO

CREATE TABLE dbo.OnboardingApplications (
    ApplicationID      INT IDENTITY(1,1) PRIMARY KEY,
    ApplicationRef     VARCHAR(30) NULL,         -- logical reference used by other services; generated only at final submission
    JourneyKey         UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID() UNIQUE,  -- journey identifier before final submission (browser + vendor_data)
    AccessTokenHash    VARBINARY(32) NOT NULL,   -- SHA-256 fingerprint of the session token granted to the browser (the token itself is not stored)

    -- Step 1 data (as entered by the applicant)
    FirstName          NVARCHAR(50) NOT NULL,
    LastName           NVARCHAR(50) NOT NULL,
    DateOfBirth        DATE NOT NULL,
    NationalityCode    CHAR(2) NOT NULL,         -- ISO 3166-1 alpha-2 (EG, SA, ...)
    IDDocumentType     VARCHAR(20) NOT NULL CHECK (IDDocumentType IN ('NationalID','Passport')),
    IDNumber           VARCHAR(20) NOT NULL,
    Mobile             VARCHAR(30) NOT NULL,
    Email              VARCHAR(100) NOT NULL,

    -- Email verification (OTP)
    OTPHash            VARBINARY(32) NULL,
    OTPExpiresAt       DATETIME2 NULL,
    OTPAttempts        TINYINT NOT NULL DEFAULT 0,
    EmailVerifiedAt    DATETIME2 NULL,

    -- Status and progress
    Status             VARCHAR(30) NOT NULL DEFAULT 'Draft'
        CHECK (Status IN ('Draft','EmailPendingVerification','EmailVerified',
                          'VerificationPending','Verified','VerificationFailed','ManualReview',
                          'PENDING_REVIEW','Submitted','ComplianceReview','Completed','Rejected','Expired')),
    CurrentStep        TINYINT NOT NULL DEFAULT 1 CHECK (CurrentStep BETWEEN 1 AND 4),  -- 1 data / 2 email / 3 identity / 4 review

    -- Review and approval step data
    TermsAcceptedAt    DATETIME2 NULL,
    PrivacyNoticeVersion VARCHAR(20) NULL,          MarketingConsent   BIT NOT NULL DEFAULT 0,

    -- References filled in later from other services' events
        CustomerRef        VARCHAR(20) NULL,
        AccountRef         VARCHAR(20) NULL,

    -- Manual review and rejection
    ReviewedByRef      VARCHAR(20) NULL,
    ReviewedDate       DATETIME2 NULL,
    RejectionReason    NVARCHAR(300) NULL,

    -- Dates
    CreatedDate        DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
    UpdatedDate        DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
    SubmittedDate      DATETIME2 NULL,
    CompletedDate      DATETIME2 NULL,
    ExpiresAt          DATETIME2 NOT NULL DEFAULT DATEADD(DAY, 30, SYSDATETIME())
);
GO

-- The reference number is unique but allows NULL for every application not yet submitted
CREATE UNIQUE INDEX UX_OnboardingApplications_ApplicationRef
    ON dbo.OnboardingApplications (ApplicationRef) WHERE ApplicationRef IS NOT NULL;
GO

-- Only one "open" application is allowed for the same ID document at a time
CREATE UNIQUE INDEX UX_OnboardingApplications_OpenIDNumber
    ON dbo.OnboardingApplications (IDDocumentType, IDNumber)
    WHERE Status IN ('Draft','EmailPendingVerification','EmailVerified',
                     'VerificationPending','Verified','VerificationFailed','ManualReview','PENDING_REVIEW','Submitted','ComplianceReview');
GO
CREATE INDEX IX_OnboardingApplications_Status ON dbo.OnboardingApplications (Status) INCLUDE (ExpiresAt);
GO

-- Dynamic Data Masking on sensitive data (presentation-level security, as in CardDB)
ALTER TABLE dbo.OnboardingApplications ALTER COLUMN IDNumber ADD MASKED WITH (FUNCTION = 'partial(0,"XXXXXXXXXX",4)');
ALTER TABLE dbo.OnboardingApplications ALTER COLUMN Mobile   ADD MASKED WITH (FUNCTION = 'partial(3,"XXXXXX",2)');
ALTER TABLE dbo.OnboardingApplications ALTER COLUMN Email    ADD MASKED WITH (FUNCTION = 'email()');
GO
