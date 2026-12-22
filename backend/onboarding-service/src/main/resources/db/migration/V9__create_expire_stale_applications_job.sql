/* ============================================================================
   12) Recurring job: expire incomplete applications
   ============================================================================ */
CREATE PROCEDURE dbo.sp_ExpireStaleApplications
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRAN;

        DECLARE @Expired TABLE (ApplicationID INT, FromStatus VARCHAR(30));

        UPDATE dbo.OnboardingApplications
        SET Status = 'Expired', UpdatedDate = SYSDATETIME()
        OUTPUT INSERTED.ApplicationID, DELETED.Status INTO @Expired (ApplicationID, FromStatus)
        WHERE Status IN ('Draft','EmailPendingVerification','EmailVerified','VerificationPending','VerificationFailed')
          AND ExpiresAt < SYSDATETIME();

        INSERT INTO dbo.ApplicationStatusHistory (ApplicationID, FromStatus, ToStatus, ChangedBy, Notes)
        SELECT ApplicationID, FromStatus, 'Expired', 'System', N'Application expired without being completed'
        FROM @Expired;

        UPDATE iv SET RawResponse = NULL
        FROM dbo.IdentityVerifications iv
        JOIN @Expired e ON e.ApplicationID = iv.ApplicationID;

        COMMIT TRAN;
        SELECT COUNT(*) AS ExpiredApplications FROM @Expired;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END
GO
