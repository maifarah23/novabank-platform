ALTER TABLE dbo.OnboardingApplications
    ADD ResumeOTPHash VARBINARY(32) NULL,
    ResumeOTPExpiresAt DATETIME2 NULL,
    ResumeOTPAttempts TINYINT NOT NULL
        CONSTRAINT DF_OnboardingApplications_ResumeOTPAttempts DEFAULT 0,
    ResumeOTPSentAt DATETIME2 NULL,
    ResumeOTPResendCount TINYINT NOT NULL
        CONSTRAINT DF_OnboardingApplications_ResumeOTPResendCount DEFAULT 0;