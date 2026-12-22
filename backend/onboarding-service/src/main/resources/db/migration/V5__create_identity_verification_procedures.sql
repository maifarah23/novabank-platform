/* ============================================================================
   8) Step 3: identity verification via the external provider (ID document + selfie)
   ============================================================================ */

-- Called after the API layer creates a verification session with the provider
-- (sending JourneyKey in the vendor_data field) and gets a session ID back
CREATE PROCEDURE dbo.sp_StartIdentityVerification
    @JourneyKey         UNIQUEIDENTIFIER,
    @AccessTokenHash    VARBINARY(32),
    @ProviderSessionID  VARCHAR(64),
    @Provider           VARCHAR(30) = 'Didit'
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        DECLARE @ApplicationID INT, @Status VARCHAR(30);
        SELECT @ApplicationID = ApplicationID, @Status = Status
        FROM dbo.OnboardingApplications WITH (UPDLOCK)
        WHERE JourneyKey = @JourneyKey AND AccessTokenHash = @AccessTokenHash;

        IF @ApplicationID IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60003, N'Application not found or invalid session token', 1;
        END

        -- The same session was reused (the provider returns the incomplete session for the same vendor_data)
        IF EXISTS (SELECT 1 FROM dbo.IdentityVerifications WHERE ProviderSessionID = @ProviderSessionID)
        BEGIN
            COMMIT TRAN;
            RETURN;
        END

        -- Identity verification (and its cost) cannot start before email verification
        IF @Status NOT IN ('EmailVerified','VerificationFailed','VerificationPending')
        BEGIN
            ROLLBACK TRAN;
            THROW 60005, N'Cannot start identity verification before email verification, or in the application''s current status', 1;
        END

        -- Each verification attempt has a cost with the provider; maximum 3 attempts per application
        IF (SELECT COUNT(*) FROM dbo.IdentityVerifications WHERE ApplicationID = @ApplicationID) >= 3
        BEGIN
            ROLLBACK TRAN;
            THROW 60006, N'Maximum number of identity verification attempts exceeded', 1;
        END

        INSERT INTO dbo.IdentityVerifications (ApplicationID, Provider, ProviderSessionID)
        VALUES (@ApplicationID, @Provider, @ProviderSessionID);

        UPDATE dbo.OnboardingApplications
        SET Status = 'VerificationPending', CurrentStep = 3, UpdatedDate = SYSDATETIME()
        WHERE ApplicationID = @ApplicationID;

        IF @Status <> 'VerificationPending'
            INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
            VALUES (@ApplicationID, @Status, 'VerificationPending', 'Applicant', N'Identity verification session started');

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO

-- Called by the webhook handler after HMAC signature verification in the API layer
CREATE PROCEDURE dbo.sp_RecordVerificationResult
    @ProviderEventKey      VARCHAR(100),
    @ProviderSessionID     VARCHAR(64),
    @SignatureValid        BIT,
    @ProviderDecision      VARCHAR(30),
    @ExtractedFullName     NVARCHAR(150) = NULL,
    @ExtractedIDNumber     VARCHAR(20)   = NULL,
    @ExtractedDateOfBirth  DATE          = NULL,
    @ExtractedGender       CHAR(1)       = NULL,
    @ExtractedAddress      NVARCHAR(250) = NULL,
    @ExtractedCity         NVARCHAR(100) = NULL,
    @DocumentExpiryDate    DATE          = NULL,
    @RawResponse           NVARCHAR(MAX),
    @LivenessResult        VARCHAR(20)   = NULL,   -- Passed / Failed / NotPerformed
    @FaceMatchScore        DECIMAL(5,2)  = NULL,   -- 0..100
    @SoftMismatches        NVARCHAR(MAX) = NULL    -- name/address mismatches computed in the API layer (JSON array)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF EXISTS (SELECT 1 FROM dbo.ExternalWebhookEvents WHERE ProviderEventKey = @ProviderEventKey) RETURN;

    INSERT INTO dbo.ExternalWebhookEvents (ProviderEventKey, ProviderSessionID, SignatureValid, Payload, Status)
    VALUES (@ProviderEventKey, @ProviderSessionID, @SignatureValid, @RawResponse, 'Received');

    -- An improperly signed notification is recorded for audit only and is not processed
    IF @SignatureValid = 0
    BEGIN
        UPDATE dbo.ExternalWebhookEvents
        SET Status = 'Ignored', ProcessedAt = SYSDATETIME(), ErrorMessage = N'Invalid signature'
        WHERE ProviderEventKey = @ProviderEventKey;
        RETURN;
    END

    BEGIN TRY
        BEGIN TRAN;

        DECLARE @VerificationID INT, @ApplicationID INT, @ApplicationRef VARCHAR(30), @Status VARCHAR(30),
                @IDNumber VARCHAR(20), @DateOfBirth DATE, @Mobile VARCHAR(30), @Email VARCHAR(100),
                @JourneyKey UNIQUEIDENTIFIER;

        SELECT @VerificationID = v.VerificationID, @ApplicationID = a.ApplicationID, @ApplicationRef = a.ApplicationRef,
               @Status = a.Status, @IDNumber = a.IDNumber, @DateOfBirth = a.DateOfBirth,
               @Mobile = a.Mobile, @Email = a.Email, @JourneyKey = a.JourneyKey
        FROM dbo.IdentityVerifications v
        JOIN dbo.OnboardingApplications a WITH (UPDLOCK) ON a.ApplicationID = v.ApplicationID
        WHERE v.ProviderSessionID = @ProviderSessionID;

        IF @VerificationID IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60010, N'Verification session is not linked to any application', 1;
        END

        -- Comparison against step 1 data (national ID/passport number + date of birth)
        DECLARE @IDMatch BIT = CASE WHEN @ExtractedIDNumber = @IDNumber THEN 1 ELSE 0 END;
        DECLARE @DOBMatch BIT = CASE WHEN @ExtractedDateOfBirth = @DateOfBirth THEN 1 ELSE 0 END;
        DECLARE @MatchResult VARCHAR(20) =
            CASE WHEN @ProviderDecision <> 'Approved' THEN 'NotApplicable'
                 WHEN @IDMatch = 1 AND @DOBMatch = 1 THEN 'Matched'
                 ELSE 'Mismatch' END;

        -- Selfie: liveness check + minimum face match score (configurable per bank policy)
        DECLARE @FaceMatchThreshold DECIMAL(5,2) = 80.00;
        DECLARE @SelfiePassed BIT =
            CASE WHEN @LivenessResult = 'Passed' AND @FaceMatchScore >= @FaceMatchThreshold THEN 1 ELSE 0 END;

        -- Collect all mismatches into one JSON value:
        --   Hard = national ID/date of birth (stops the application), Soft = name/address (shown only)
        DECLARE @Hard TABLE (field VARCHAR(30), submitted NVARCHAR(150), extracted NVARCHAR(150), severity VARCHAR(10));
        IF @ProviderDecision = 'Approved'
        BEGIN
            IF @IDMatch = 0
                INSERT INTO @Hard VALUES ('idNumber', @IDNumber, @ExtractedIDNumber, 'Hard');
            IF @DOBMatch = 0
                INSERT INTO @Hard VALUES ('dateOfBirth', CONVERT(VARCHAR(10), @DateOfBirth, 23),
                                          CONVERT(VARCHAR(10), @ExtractedDateOfBirth, 23), 'Hard');
            IF @SoftMismatches IS NOT NULL AND ISJSON(@SoftMismatches) = 1
                INSERT INTO @Hard (field, submitted, extracted, severity)
                SELECT field, submitted, extracted, 'Soft'
                FROM OPENJSON(@SoftMismatches)
                     WITH (field VARCHAR(30) '$.field', submitted NVARCHAR(150) '$.submitted', extracted NVARCHAR(150) '$.extracted');
        END
        DECLARE @MismatchDetails NVARCHAR(MAX) =
            CASE WHEN EXISTS (SELECT 1 FROM @Hard)
                 THEN (SELECT field, submitted, extracted, severity FROM @Hard FOR JSON PATH) END;

        UPDATE dbo.IdentityVerifications
        SET ProviderDecision     = @ProviderDecision,
            ExtractedFullName    = @ExtractedFullName,
            ExtractedIDNumber    = @ExtractedIDNumber,
            ExtractedDateOfBirth = @ExtractedDateOfBirth,
            ExtractedGender      = @ExtractedGender,
            ExtractedAddress     = @ExtractedAddress,
            ExtractedCity        = @ExtractedCity,
            DocumentExpiryDate   = @DocumentExpiryDate,
            IDNumberMatch        = CASE WHEN @ProviderDecision = 'Approved' THEN @IDMatch END,
            DateOfBirthMatch     = CASE WHEN @ProviderDecision = 'Approved' THEN @DOBMatch END,
            MatchResult          = @MatchResult,
            LivenessResult       = @LivenessResult,
            FaceMatchScore       = @FaceMatchScore,
            MismatchDetails      = @MismatchDetails,
            RawResponse          = @RawResponse,
            CompletedDate        = CASE WHEN @ProviderDecision IN ('Approved','Declined','Abandoned','Expired') THEN SYSDATETIME() END
        WHERE VerificationID = @VerificationID;

        -- Determine the application's new status
        -- Verified even with Soft mismatches present: the user sees them on the review screen and continues
        DECLARE @NewStatus VARCHAR(30) =
            CASE
                WHEN @ProviderDecision = 'Approved' AND @SelfiePassed = 0          THEN 'VerificationFailed'
                WHEN @ProviderDecision = 'Approved' AND @MatchResult = 'Matched'  THEN 'Verified'
                WHEN @ProviderDecision = 'Approved' AND @MatchResult = 'Mismatch' THEN 'ManualReview'
                WHEN @ProviderDecision IN ('Declined','Abandoned','Expired')      THEN 'VerificationFailed'
                ELSE @Status  -- Not Started / In Progress / In Review: no change
            END;

        -- Don't change the status of an application that has already moved past the verification stage (a late notification from the provider)
        IF @Status = 'VerificationPending' AND @NewStatus <> @Status
        BEGIN
            UPDATE dbo.OnboardingApplications
            SET Status = @NewStatus,
                CurrentStep = CASE WHEN @NewStatus = 'Verified' THEN 4 ELSE CurrentStep END,
                UpdatedDate = SYSDATETIME()
            WHERE ApplicationID = @ApplicationID;

            INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
            VALUES (@ApplicationID, @Status, @NewStatus, 'Provider',
                    CONCAT(N'Provider decision: ', @ProviderDecision, N' / Match result: ', @MatchResult,
                           N' / Selfie: ', ISNULL(@LivenessResult, 'NotPerformed'), N' ', ISNULL(CAST(@FaceMatchScore AS VARCHAR(10)), '-')));

            -- There is no ApplicationRef yet before final submission; events carry JourneyKey
            IF @NewStatus = 'VerificationFailed'
                INSERT INTO dbo.OutboxEvents (EventType, AggregateType, AggregateID, Payload)
                VALUES ('IdentityVerificationRejected', 'Journey', CAST(@JourneyKey AS VARCHAR(50)),
                        (SELECT @JourneyKey AS journeyKey, @ProviderDecision AS decision,
                                CASE WHEN @ProviderDecision = 'Approved' AND @SelfiePassed = 0 THEN 'SelfieCheckFailed' END AS reason,
                                @Mobile AS mobile, @Email AS email
                         FOR JSON PATH, WITHOUT_ARRAY_WRAPPER));

            IF @NewStatus = 'ManualReview'
                INSERT INTO dbo.OutboxEvents (EventType, AggregateType, AggregateID, Payload)
                VALUES ('OnboardingManualReviewRequired', 'Journey', CAST(@JourneyKey AS VARCHAR(50)),
                        (SELECT @JourneyKey AS journeyKey, @IDMatch AS idNumberMatch, @DOBMatch AS dateOfBirthMatch
                         FOR JSON PATH, WITHOUT_ARRAY_WRAPPER));
        END

        UPDATE dbo.ExternalWebhookEvents SET Status = 'Processed', ProcessedAt = SYSDATETIME()
        WHERE ProviderEventKey = @ProviderEventKey;

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        UPDATE dbo.ExternalWebhookEvents SET Status = 'Failed', ErrorMessage = ERROR_MESSAGE(), ProcessedAt = SYSDATETIME()
        WHERE ProviderEventKey = @ProviderEventKey;
    END CATCH
END
GO
