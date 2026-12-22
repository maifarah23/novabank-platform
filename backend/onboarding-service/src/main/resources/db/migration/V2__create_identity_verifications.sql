/* ============================================================================
   2) Identity verification results (external provider data — kept separate
      from user-entered data)
   ============================================================================ */
CREATE TABLE dbo.IdentityVerifications (
    VerificationID        INT IDENTITY(1,1) PRIMARY KEY,
    ApplicationID         INT NOT NULL,
    Provider              VARCHAR(30) NOT NULL DEFAULT 'Didit',
    ProviderSessionID     VARCHAR(64) NOT NULL UNIQUE,
    ProviderDecision      VARCHAR(30) NOT NULL DEFAULT 'Not Started'
        CHECK (ProviderDecision IN ('Not Started','In Progress','In Review','Approved','Declined','Abandoned','Expired')),

    -- Data extracted from the ID document
    ExtractedFullName     NVARCHAR(150) NULL,
    ExtractedIDNumber     VARCHAR(20) NULL,
    ExtractedDateOfBirth  DATE NULL,
    ExtractedGender       CHAR(1) NULL CHECK (ExtractedGender IN ('M','F')),
    ExtractedAddress      NVARCHAR(250) NULL,
    ExtractedCity         NVARCHAR(100) NULL,
    DocumentExpiryDate    DATE NULL,

    -- Comparison result against step 1 data
    IDNumberMatch         BIT NULL,
    DateOfBirthMatch      BIT NULL,
    MatchResult           VARCHAR(20) NOT NULL DEFAULT 'Pending'
        CHECK (MatchResult IN ('Pending','Matched','Mismatch','NotApplicable')),

    -- Selfie verification
    LivenessResult        VARCHAR(20) NULL CHECK (LivenessResult IN ('Passed','Failed','NotPerformed')),
    FaceMatchScore        DECIMAL(5,2) NULL CHECK (FaceMatchScore BETWEEN 0 AND 100),  -- selfie-to-ID-photo match score

    -- Every mismatch between user data and document data (JSON):
    -- [{"field":"lastName","submitted":"...","extracted":"...","severity":"Soft"}, ...]
    MismatchDetails       NVARCHAR(MAX) NULL CHECK (MismatchDetails IS NULL OR ISJSON(MismatchDetails) = 1),

    RawResponse           NVARCHAR(MAX) NULL,   -- the full response as received from the provider (for audit)
    StartedDate           DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
    CompletedDate         DATETIME2 NULL,
    CONSTRAINT FK_IdentityVerifications_Application FOREIGN KEY (ApplicationID) REFERENCES dbo.OnboardingApplications(ApplicationID)
);
GO
CREATE INDEX IX_IdentityVerifications_ApplicationID ON dbo.IdentityVerifications (ApplicationID);
GO
ALTER TABLE dbo.IdentityVerifications ALTER COLUMN ExtractedIDNumber ADD MASKED WITH (FUNCTION = 'partial(0,"XXXXXXXXXX",4)');
GO
