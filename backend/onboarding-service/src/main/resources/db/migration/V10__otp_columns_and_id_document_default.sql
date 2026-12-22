/* ============================================================================
   V10: changes needed now that Java (not procedures) writes the data
   ============================================================================ */

-- 1) IDDocumentType is not in the entity any more, so the database fills it
ALTER TABLE dbo.OnboardingApplications
    ADD CONSTRAINT DF_OnboardingApplications_IDDocumentType
        DEFAULT 'NationalID' FOR IDDocumentType;
GO

-- 2) When the last OTP email was sent (used for the 60-second resend wait)
ALTER TABLE dbo.OnboardingApplications
    ADD OTPSentAt DATETIME2 NULL;
GO

-- 3) How many times the OTP was resent (stops email spam)
ALTER TABLE dbo.OnboardingApplications
    ADD OTPResendCount TINYINT NOT NULL
    CONSTRAINT DF_OnboardingApplications_OTPResendCount DEFAULT 0;
GO