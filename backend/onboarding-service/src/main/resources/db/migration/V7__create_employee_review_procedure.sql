
/* ============================================================================
   10) Employee decision (requires the REVIEW_ONBOARDING permission in IdentityAccessDB)
   ============================================================================ */
CREATE PROCEDURE dbo.sp_ReviewApplication
    @ApplicationRef  VARCHAR(30) = NULL,
    @ReviewerRef     VARCHAR(20),
    @Decision        VARCHAR(10),   -- Approve / Reject
    @Notes           NVARCHAR(300) = NULL,
    @JourneyKey      UNIQUEIDENTIFIER = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        DECLARE @ApplicationID INT, @Status VARCHAR(30), @Mobile VARCHAR(30), @Email VARCHAR(100),
                @Ref VARCHAR(30), @Key UNIQUEIDENTIFIER;
        SELECT @ApplicationID = ApplicationID, @Status = Status, @Mobile = Mobile, @Email = Email,
               @Ref = ApplicationRef, @Key = JourneyKey
        FROM dbo.OnboardingApplications WITH (UPDLOCK)
        WHERE (@ApplicationRef IS NOT NULL AND ApplicationRef = @ApplicationRef)
           OR (@JourneyKey IS NOT NULL AND JourneyKey = @JourneyKey);

        IF @ApplicationID IS NULL OR @Status NOT IN ('ManualReview','PENDING_REVIEW')
        BEGIN
            ROLLBACK TRAN;
            THROW 60009, N'Application not found or not awaiting an employee decision', 1;
        END

        IF @Decision NOT IN ('Approve','Reject')
        BEGIN
            ROLLBACK TRAN;
            THROW 60011, N'Review decision must be Approve or Reject', 1;
        END

        DECLARE @NewStatus VARCHAR(30) =
            CASE WHEN @Decision = 'Reject'        THEN 'Rejected'
                 WHEN @Status = 'ManualReview'    THEN 'Verified'
                 ELSE 'Submitted' END;   -- PENDING_REVIEW + Approve

        UPDATE dbo.OnboardingApplications
        SET Status = @NewStatus,
            CurrentStep = CASE WHEN @NewStatus = 'Verified' THEN 4 ELSE CurrentStep END,
            ReviewedByRef = @ReviewerRef, ReviewedDate = SYSDATETIME(),
            RejectionReason = CASE WHEN @NewStatus = 'Rejected' THEN @Notes END,
            UpdatedDate = SYSDATETIME()
        WHERE ApplicationID = @ApplicationID;

        INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
        VALUES (@ApplicationID, @Status, @NewStatus, @ReviewerRef, @Notes);

        IF @NewStatus = 'Rejected'
            INSERT INTO dbo.OutboxEvents (EventType, AggregateType, AggregateID, Payload)
            VALUES ('OnboardingApplicationRejected', 'Application', ISNULL(@Ref, CAST(@Key AS VARCHAR(50))),
                    (SELECT @Ref AS applicationRef, @Key AS journeyKey,
                            CASE WHEN @Status = 'ManualReview' THEN N'ManualReview' ELSE N'FinalReview' END AS stage,
                            @Mobile AS mobile, @Email AS email
                     FOR JSON PATH, WITHOUT_ARRAY_WRAPPER));

        -- Final approval: the event carries everything CustomerDB needs to officially register the customer
        IF @NewStatus = 'Submitted'
            INSERT INTO dbo.OutboxEvents (EventType, AggregateType, AggregateID, Payload)
            SELECT 'OnboardingApplicationSubmitted', 'Application', r.ApplicationRef,
                   (SELECT r.ApplicationRef AS applicationRef,
                           r.FirstName AS firstName, r.LastName AS lastName,
                           r.DateOfBirth AS dateOfBirth, r.NationalityCode AS nationalityCode,
                           r.IDDocumentType AS idDocumentType, r.IDNumber AS idNumber,
                           r.Mobile AS mobile, r.Email AS email,
                           r.ExtractedGender AS gender, r.ExtractedAddress AS address, r.ExtractedCity AS city,
                           r.Provider AS kycProvider, r.ProviderSessionID AS kycReference, r.VerifiedDate AS kycVerifiedDate,
                           a.MarketingConsent AS marketingConsent,
                           r.PrivacyNoticeVersion AS privacyNoticeVersion, r.TermsAcceptedAt AS consentAcceptedAt,
                           @ReviewerRef AS approvedBy
                    FOR JSON PATH, WITHOUT_ARRAY_WRAPPER)
            FROM dbo.vw_ApplicationReview r
            JOIN dbo.OnboardingApplications a ON a.ApplicationID = r.ApplicationID
            WHERE r.ApplicationID = @ApplicationID;

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO
