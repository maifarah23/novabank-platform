/* ============================================================================
   7) Step 1: create the application and update personal data
   ============================================================================ */

-- Called when the user presses Next for the first time in step 1
CREATE PROCEDURE dbo.sp_CreateApplication
    @AccessTokenHash  VARBINARY(32),
    @FirstName        NVARCHAR(50),
    @LastName         NVARCHAR(50),
    @DateOfBirth      DATE,
    @NationalityCode  CHAR(2),
    @IDDocumentType   VARCHAR(20),
    @IDNumber         VARCHAR(20),
    @Mobile           VARCHAR(30),
    @Email            VARCHAR(100)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        -- Minimum age is 21 (same rule enforced in the UI)
        IF DATEADD(YEAR, 21, @DateOfBirth) > CAST(GETDATE() AS DATE)
        BEGIN
            ROLLBACK TRAN;
            THROW 60001, N'Minimum age to open an account is 21 years', 1;
        END

        IF EXISTS (SELECT 1 FROM dbo.OnboardingApplications
                   WHERE IDDocumentType = @IDDocumentType AND IDNumber = @IDNumber
                     AND Status IN ('Draft','EmailPendingVerification','EmailVerified',
                                    'VerificationPending','Verified','VerificationFailed','ManualReview','PENDING_REVIEW','Submitted','ComplianceReview'))
        BEGIN
            ROLLBACK TRAN;
            THROW 60002, N'An open application already exists for this ID number', 1;
        END

        INSERT INTO dbo.OnboardingApplications
            (AccessTokenHash, FirstName, LastName, DateOfBirth, NationalityCode, IDDocumentType, IDNumber, Mobile, Email, CurrentStep)
        VALUES
            (@AccessTokenHash, @FirstName, @LastName, @DateOfBirth, @NationalityCode, @IDDocumentType, @IDNumber, @Mobile, @Email, 2);

        DECLARE @NewID INT = SCOPE_IDENTITY();

        INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
        VALUES (@NewID, NULL, 'Draft', 'Applicant', N'Personal data saved (step 1)');

        COMMIT TRAN;
        -- The official reference number is not generated here; the browser only gets the journey key
        SELECT JourneyKey FROM dbo.OnboardingApplications WHERE ApplicationID = @NewID;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO

-- Called if the user goes back to step 1 and edits their data (PATCH instead of creating a new application)
CREATE PROCEDURE dbo.sp_UpdatePersonalInfo
    @JourneyKey       UNIQUEIDENTIFIER,
    @AccessTokenHash  VARBINARY(32),
    @FirstName        NVARCHAR(50),
    @LastName         NVARCHAR(50),
    @DateOfBirth      DATE,
    @NationalityCode  CHAR(2),
    @IDDocumentType   VARCHAR(20),
    @IDNumber         VARCHAR(20),
    @Mobile           VARCHAR(30),
    @Email            VARCHAR(100)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        DECLARE @ApplicationID INT, @Status VARCHAR(30), @OldEmail VARCHAR(100), @EmailVerifiedAt DATETIME2;
        SELECT @ApplicationID = ApplicationID, @Status = Status, @OldEmail = Email, @EmailVerifiedAt = EmailVerifiedAt
        FROM dbo.OnboardingApplications WITH (UPDLOCK)
        WHERE JourneyKey = @JourneyKey AND AccessTokenHash = @AccessTokenHash;

        IF @ApplicationID IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60003, N'Application not found or invalid session token', 1;
        END

        -- Once identity verification succeeds, personal data can no longer be edited (data is now tied to the verification result)
        IF @Status NOT IN ('Draft','EmailPendingVerification','EmailVerified','VerificationFailed')
        BEGIN
            ROLLBACK TRAN;
            THROW 60004, N'Personal data cannot be updated in the application''s current status', 1;
        END

        IF DATEADD(YEAR, 21, @DateOfBirth) > CAST(GETDATE() AS DATE)
        BEGIN
            ROLLBACK TRAN;
            THROW 60001, N'Minimum age to open an account is 21 years', 1;
        END

        -- Changing the email cancels its previous verification; the same email keeps its verification
        DECLARE @EmailChanged BIT = CASE WHEN @Email = @OldEmail THEN 0 ELSE 1 END;
        DECLARE @NewStatus VARCHAR(30) =
            CASE WHEN @EmailChanged = 0 AND @EmailVerifiedAt IS NOT NULL THEN 'EmailVerified' ELSE 'Draft' END;

        UPDATE dbo.OnboardingApplications
        SET FirstName = @FirstName, LastName = @LastName, DateOfBirth = @DateOfBirth,
            NationalityCode = @NationalityCode, IDDocumentType = @IDDocumentType, IDNumber = @IDNumber,
            Mobile = @Mobile, Email = @Email,
            EmailVerifiedAt = CASE WHEN @EmailChanged = 1 THEN NULL ELSE EmailVerifiedAt END,
            OTPHash = CASE WHEN @EmailChanged = 1 THEN NULL ELSE OTPHash END,
            OTPExpiresAt = CASE WHEN @EmailChanged = 1 THEN NULL ELSE OTPExpiresAt END,
            OTPAttempts = CASE WHEN @EmailChanged = 1 THEN 0 ELSE OTPAttempts END,
            Status = @NewStatus, UpdatedDate = SYSDATETIME()
        WHERE ApplicationID = @ApplicationID;

        INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
        VALUES (@ApplicationID, @Status, @NewStatus, 'Applicant',
                CASE WHEN @EmailChanged = 1 THEN N'Personal data updated (email change requires re-verification)'
                     ELSE N'Personal data updated' END);

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO

/* ============================================================================
   7-b) Email verification via OTP code
   ============================================================================ */
CREATE PROCEDURE dbo.sp_SendEmailOTP
    @JourneyKey       UNIQUEIDENTIFIER,
    @AccessTokenHash  VARBINARY(32),
    @OTPHash          VARBINARY(32)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        DECLARE @ApplicationID INT, @Status VARCHAR(30), @OTPExpiresAt DATETIME2;
        SELECT @ApplicationID = ApplicationID, @Status = Status, @OTPExpiresAt = OTPExpiresAt
        FROM dbo.OnboardingApplications WITH (UPDLOCK)
        WHERE JourneyKey = @JourneyKey AND AccessTokenHash = @AccessTokenHash;

        IF @ApplicationID IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60003, N'Application not found or invalid session token', 1;
        END

        IF @Status NOT IN ('Draft','EmailPendingVerification')
        BEGIN
            ROLLBACK TRAN;
            THROW 60012, N'Cannot send a verification code in the application''s current status', 1;
        END

        -- Last send time = expiry time - 10 minutes
        IF @OTPExpiresAt IS NOT NULL AND DATEADD(MINUTE, -10, @OTPExpiresAt) > DATEADD(SECOND, -60, SYSDATETIME())
        BEGIN
            ROLLBACK TRAN;
            THROW 60013, N'Please wait a minute before requesting a new code', 1;
        END

        UPDATE dbo.OnboardingApplications
        SET OTPHash = @OTPHash, OTPExpiresAt = DATEADD(MINUTE, 10, SYSDATETIME()), OTPAttempts = 0,
            Status = 'EmailPendingVerification', CurrentStep = 2, UpdatedDate = SYSDATETIME()
        WHERE ApplicationID = @ApplicationID;

        IF @Status <> 'EmailPendingVerification'
            INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
            VALUES (@ApplicationID, @Status, 'EmailPendingVerification', 'Applicant', N'Verification code sent to email');

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO

-- Returns a result (Verified, RemainingAttempts) instead of an error on a wrong code,
-- so the attempt counter is still saved (an error would have rolled back the counter update)
CREATE PROCEDURE dbo.sp_VerifyEmailOTP
    @JourneyKey       UNIQUEIDENTIFIER,
    @AccessTokenHash  VARBINARY(32),
    @OTPHash          VARBINARY(32)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        DECLARE @ApplicationID INT, @Status VARCHAR(30), @StoredHash VARBINARY(32),
                @OTPExpiresAt DATETIME2, @OTPAttempts TINYINT;
        SELECT @ApplicationID = ApplicationID, @Status = Status, @StoredHash = OTPHash,
               @OTPExpiresAt = OTPExpiresAt, @OTPAttempts = OTPAttempts
        FROM dbo.OnboardingApplications WITH (UPDLOCK)
        WHERE JourneyKey = @JourneyKey AND AccessTokenHash = @AccessTokenHash;

        IF @ApplicationID IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60003, N'Application not found or invalid session token', 1;
        END

        IF @Status <> 'EmailPendingVerification' OR @StoredHash IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60014, N'No active verification code for this application', 1;
        END

        IF @OTPExpiresAt < SYSDATETIME() OR @OTPAttempts >= 5
        BEGIN
            ROLLBACK TRAN;
            THROW 60015, N'The code has expired or the maximum number of attempts was exceeded; please request a new code', 1;
        END

        IF @OTPHash <> @StoredHash
        BEGIN
            UPDATE dbo.OnboardingApplications
            SET OTPAttempts = OTPAttempts + 1, UpdatedDate = SYSDATETIME()
            WHERE ApplicationID = @ApplicationID;

            COMMIT TRAN;
            SELECT CAST(0 AS BIT) AS Verified, 5 - (@OTPAttempts + 1) AS RemainingAttempts;
            RETURN;
        END

        UPDATE dbo.OnboardingApplications
        SET EmailVerifiedAt = SYSDATETIME(), OTPHash = NULL, OTPExpiresAt = NULL, OTPAttempts = 0,
            Status = 'EmailVerified', CurrentStep = 3, UpdatedDate = SYSDATETIME()
        WHERE ApplicationID = @ApplicationID;

        INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
        VALUES (@ApplicationID, @Status, 'EmailVerified', 'Applicant', N'Email verified');

        COMMIT TRAN;
        SELECT CAST(1 AS BIT) AS Verified, 0 AS RemainingAttempts;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO
