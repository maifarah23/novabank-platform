
DECLARE @constraintName SYSNAME;

SELECT TOP (1)
            @constraintName = name
FROM sys.check_constraints
WHERE parent_object_id =
      OBJECT_ID(N'dbo.IdentityVerifications')
  AND definition LIKE N'%ProviderDecision%';

IF @constraintName IS NOT NULL
BEGIN
    DECLARE @sql NVARCHAR(MAX);

    SET @sql =
        N'ALTER TABLE dbo.IdentityVerifications DROP CONSTRAINT '
        + QUOTENAME(@constraintName);

EXEC sys.sp_executesql @sql;
END;

ALTER TABLE dbo.IdentityVerifications
    ADD CONSTRAINT CK_IdentityVerifications_ProviderDecision
        CHECK (
            ProviderDecision IN (
                                 'Not Started',
                                 'In Progress',
                                 'Awaiting User',
                                 'In Review',
                                 'Approved',
                                 'Declined',
                                 'Resubmitted',
                                 'Abandoned',
                                 'Expired',
                                 'Kyc Expired'
                )
            );
