/* ============================================================================
   11) Event consumers — tracking the application after submission until the
       account is opened
   ============================================================================ */

-- From CustomerDB: the applicant has been registered as an official customer
CREATE PROCEDURE dbo.sp_ConsumeEvent_CustomerRegistered
    @EventID         UNIQUEIDENTIFIER,
    @ApplicationRef  VARCHAR(30) = NULL,
    @CustomerRef     VARCHAR(20)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF EXISTS (SELECT 1 FROM dbo.InboxEvents WHERE EventID = @EventID) RETURN;

    INSERT INTO dbo.InboxEvents (EventID, SourceService, EventType, Payload, Status)
    VALUES (@EventID, 'CustomerDB', 'CustomerRegistered',
            (SELECT @ApplicationRef AS applicationRef, @CustomerRef AS customerRef FOR JSON PATH, WITHOUT_ARRAY_WRAPPER), 'Received');

    BEGIN TRY
        BEGIN TRAN;

        -- Branch customers (without an ApplicationRef) are not relevant to this service
        IF @ApplicationRef IS NOT NULL
        BEGIN
            DECLARE @ApplicationID INT;
            SELECT @ApplicationID = ApplicationID FROM dbo.OnboardingApplications WHERE ApplicationRef = @ApplicationRef;

            IF @ApplicationID IS NOT NULL
            BEGIN
                UPDATE dbo.OnboardingApplications
                SET CustomerRef = @CustomerRef, UpdatedDate = SYSDATETIME()
                WHERE ApplicationID = @ApplicationID;

                INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
                VALUES (@ApplicationID, 'Submitted', 'Submitted', 'CustomerDB', CONCAT(N'Registered as customer: ', @CustomerRef));
            END
        END

        UPDATE dbo.InboxEvents SET Status = 'Processed', ProcessedAt = SYSDATETIME() WHERE EventID = @EventID;
        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        UPDATE dbo.InboxEvents SET Status = 'Failed', ErrorMessage = ERROR_MESSAGE() WHERE EventID = @EventID;
    END CATCH
END
GO

-- From CustomerDB: registration could not be completed (e.g. the applicant is already a registered customer)
CREATE PROCEDURE dbo.sp_ConsumeEvent_CustomerRegistrationRejected
    @EventID         UNIQUEIDENTIFIER,
    @ApplicationRef  VARCHAR(30),
    @Reason          NVARCHAR(300)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF EXISTS (SELECT 1 FROM dbo.InboxEvents WHERE EventID = @EventID) RETURN;

    INSERT INTO dbo.InboxEvents (EventID, SourceService, EventType, Payload, Status)
    VALUES (@EventID, 'CustomerDB', 'CustomerRegistrationRejected',
            (SELECT @ApplicationRef AS applicationRef, @Reason AS reason FOR JSON PATH, WITHOUT_ARRAY_WRAPPER), 'Received');

    BEGIN TRY
        BEGIN TRAN;

        DECLARE @ApplicationID INT, @Status VARCHAR(30);
        SELECT @ApplicationID = ApplicationID, @Status = Status
        FROM dbo.OnboardingApplications WHERE ApplicationRef = @ApplicationRef;

        IF @ApplicationID IS NOT NULL AND @Status = 'Submitted'
        BEGIN
            UPDATE dbo.OnboardingApplications
            SET Status = 'Rejected', RejectionReason = @Reason, UpdatedDate = SYSDATETIME()
            WHERE ApplicationID = @ApplicationID;

            INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
            VALUES (@ApplicationID, @Status, 'Rejected', 'CustomerDB', @Reason);
        END

        UPDATE dbo.InboxEvents SET Status = 'Processed', ProcessedAt = SYSDATETIME() WHERE EventID = @EventID;
        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        UPDATE dbo.InboxEvents SET Status = 'Failed', ErrorMessage = ERROR_MESSAGE() WHERE EventID = @EventID;
    END CATCH
END
GO

-- From ComplianceDB: compliance screening result (Cleared / Flagged / Rejected)
CREATE PROCEDURE dbo.sp_ConsumeEvent_CustomerScreeningCompleted
    @EventID          UNIQUEIDENTIFIER,
    @ApplicationRef   VARCHAR(30) = NULL,
    @CustomerRef      VARCHAR(20),
    @ScreeningResult  VARCHAR(20)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF EXISTS (SELECT 1 FROM dbo.InboxEvents WHERE EventID = @EventID) RETURN;

    INSERT INTO dbo.InboxEvents (EventID, SourceService, EventType, Payload, Status)
    VALUES (@EventID, 'ComplianceDB', 'CustomerScreeningCompleted',
            (SELECT @ApplicationRef AS applicationRef, @CustomerRef AS customerRef, @ScreeningResult AS screeningResult
             FOR JSON PATH, WITHOUT_ARRAY_WRAPPER), 'Received');

    BEGIN TRY
        BEGIN TRAN;

        IF @ApplicationRef IS NOT NULL
        BEGIN
            DECLARE @ApplicationID INT, @Status VARCHAR(30), @Mobile VARCHAR(30), @Email VARCHAR(100);
            SELECT @ApplicationID = ApplicationID, @Status = Status, @Mobile = Mobile, @Email = Email
            FROM dbo.OnboardingApplications WHERE ApplicationRef = @ApplicationRef;

            DECLARE @NewStatus VARCHAR(30) =
                CASE @ScreeningResult
                    WHEN 'Flagged'  THEN 'ComplianceReview'
                    WHEN 'Rejected' THEN 'Rejected'
                    ELSE @Status   -- Cleared: the application stays Submitted until AccountOpened arrives
                END;

            IF @ApplicationID IS NOT NULL AND @Status IN ('Submitted','ComplianceReview') AND @NewStatus <> @Status
            BEGIN
                UPDATE dbo.OnboardingApplications
                SET Status = @NewStatus,
                    RejectionReason = CASE WHEN @NewStatus = 'Rejected' THEN N'Did not pass compliance screening' ELSE RejectionReason END,
                    UpdatedDate = SYSDATETIME()
                WHERE ApplicationID = @ApplicationID;

                INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
                VALUES (@ApplicationID, @Status, @NewStatus, 'ComplianceDB', CONCAT(N'Compliance screening result: ', @ScreeningResult));

                IF @NewStatus = 'Rejected'
                    INSERT INTO dbo.OutboxEvents (EventType, AggregateType, AggregateID, Payload)
                    VALUES ('OnboardingApplicationRejected', 'Application', @ApplicationRef,
                            (SELECT @ApplicationRef AS applicationRef, N'Compliance' AS stage,
                                    @Mobile AS mobile, @Email AS email
                             FOR JSON PATH, WITHOUT_ARRAY_WRAPPER));
            END
        END

        UPDATE dbo.InboxEvents SET Status = 'Processed', ProcessedAt = SYSDATETIME() WHERE EventID = @EventID;
        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        UPDATE dbo.InboxEvents SET Status = 'Failed', ErrorMessage = ERROR_MESSAGE() WHERE EventID = @EventID;
    END CATCH
END
GO

-- From AccountDB: the account has been opened — end of the journey
CREATE PROCEDURE dbo.sp_ConsumeEvent_AccountOpened
    @EventID         UNIQUEIDENTIFIER,
    @ApplicationRef  VARCHAR(30) = NULL,
    @AccountNumber   VARCHAR(20)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF EXISTS (SELECT 1 FROM dbo.InboxEvents WHERE EventID = @EventID) RETURN;

    INSERT INTO dbo.InboxEvents (EventID, SourceService, EventType, Payload, Status)
    VALUES (@EventID, 'AccountDB', 'AccountOpened',
            (SELECT @ApplicationRef AS applicationRef, @AccountNumber AS accountNumber FOR JSON PATH, WITHOUT_ARRAY_WRAPPER), 'Received');

    BEGIN TRY
        BEGIN TRAN;

        IF @ApplicationRef IS NOT NULL
        BEGIN
            DECLARE @ApplicationID INT, @Status VARCHAR(30);
            SELECT @ApplicationID = ApplicationID, @Status = Status
            FROM dbo.OnboardingApplications WHERE ApplicationRef = @ApplicationRef;

            IF @ApplicationID IS NOT NULL AND @Status IN ('Submitted','ComplianceReview')
            BEGIN
                UPDATE dbo.OnboardingApplications
                SET Status = 'Completed', AccountRef = @AccountNumber,
                    CompletedDate = SYSDATETIME(), UpdatedDate = SYSDATETIME()
                WHERE ApplicationID = @ApplicationID;

                INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
                VALUES (@ApplicationID, @Status, 'Completed', 'AccountDB', CONCAT(N'Account opened: ', @AccountNumber));
            END
        END

        UPDATE dbo.InboxEvents SET Status = 'Processed', ProcessedAt = SYSDATETIME() WHERE EventID = @EventID;
        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        UPDATE dbo.InboxEvents SET Status = 'Failed', ErrorMessage = ERROR_MESSAGE() WHERE EventID = @EventID;
    END CATCH
END
GO
