/* ============================================================================
   9) Step 4: display data for review, then approval and submission
   ============================================================================ */

-- What the user sees on the review screen: their data + verification result + mismatches
CREATE VIEW dbo.vw_ApplicationReview
AS
SELECT a.ApplicationID, a.ApplicationRef, a.Status, a.CurrentStep,
       a.FirstName, a.LastName, a.DateOfBirth, a.NationalityCode, a.IDDocumentType, a.IDNumber,
       a.Mobile, a.Email,
       v.Provider, v.ProviderSessionID, v.ProviderDecision,
       v.ExtractedFullName, v.ExtractedGender, v.ExtractedAddress, v.ExtractedCity, v.DocumentExpiryDate,
       v.MatchResult, v.CompletedDate AS VerifiedDate,
       a.JourneyKey, a.EmailVerifiedAt, a.PrivacyNoticeVersion, a.TermsAcceptedAt,
       v.LivenessResult, v.FaceMatchScore, v.MismatchDetails
FROM dbo.OnboardingApplications a
OUTER APPLY (
    SELECT TOP (1) iv.*
    FROM dbo.IdentityVerifications iv
    WHERE iv.ApplicationID = a.ApplicationID
    ORDER BY iv.VerificationID DESC
) v;
GO

-- The submit button on the review step: records privacy policy acceptance (time + version number),
-- generates the official reference number, and status becomes PENDING_REVIEW awaiting the employee's decision.
-- The account-opening Saga does not start here; it starts after employee approval (sp_ReviewApplication)
CREATE PROCEDURE dbo.sp_SubmitApplication
    @JourneyKey            UNIQUEIDENTIFIER,
    @AccessTokenHash       VARBINARY(32),
    @TermsAccepted         BIT,
    @PrivacyNoticeVersion  VARCHAR(20),
    @MarketingConsent      BIT = 0
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        DECLARE @ApplicationID INT, @Status VARCHAR(30), @Mobile VARCHAR(30), @Email VARCHAR(100);
        SELECT @ApplicationID = ApplicationID, @Status = Status, @Mobile = Mobile, @Email = Email
        FROM dbo.OnboardingApplications WITH (UPDLOCK)
        WHERE JourneyKey = @JourneyKey AND AccessTokenHash = @AccessTokenHash;

        IF @ApplicationID IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60003, N'Application not found or invalid session token', 1;
        END

        IF @Status <> 'Verified'
        BEGIN
            ROLLBACK TRAN;
            THROW 60007, N'Cannot submit the application before identity verification is complete', 1;
        END

        IF ISNULL(@TermsAccepted, 0) = 0
        BEGIN
            ROLLBACK TRAN;
            THROW 60008, N'The privacy policy must be accepted', 1;
        END

        IF NULLIF(LTRIM(RTRIM(@PrivacyNoticeVersion)), '') IS NULL
        BEGIN
            ROLLBACK TRAN;
            THROW 60016, N'Privacy policy version number is required', 1;
        END

        -- The official reference number is generated only here (only an application that is actually submitted gets one)
        DECLARE @ApplicationRef VARCHAR(30) = CONCAT('APP-', NEXT VALUE FOR dbo.ApplicationRefSeq);

        UPDATE dbo.OnboardingApplications
        SET ApplicationRef = @ApplicationRef,
            Status = 'PENDING_REVIEW',
            TermsAcceptedAt = SYSDATETIME(), PrivacyNoticeVersion = @PrivacyNoticeVersion,
            MarketingConsent = ISNULL(@MarketingConsent, 0),
            SubmittedDate = SYSDATETIME(), UpdatedDate = SYSDATETIME()
        WHERE ApplicationID = @ApplicationID;

        INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
        VALUES (@ApplicationID, @Status, 'PENDING_REVIEW', 'Applicant',
                CONCAT(N'Privacy policy accepted (version ', @PrivacyNoticeVersion, N') and application ', @ApplicationRef, N' submitted'));

        -- Consumed by NotificationDB: "Your application number ... has been received"
        INSERT INTO dbo.OutboxEvents (EventType, AggregateType, AggregateID, Payload)
        VALUES ('OnboardingApplicationReceived', 'Application', @ApplicationRef,
                (SELECT @ApplicationRef AS applicationRef, @Mobile AS mobile, @Email AS email
                 FOR JSON PATH, WITHOUT_ARRAY_WRAPPER));

        COMMIT TRAN;
        SELECT @ApplicationRef AS ApplicationRef;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO
