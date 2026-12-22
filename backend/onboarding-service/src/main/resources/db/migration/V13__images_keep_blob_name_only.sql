-- V13: keep only the blob name + type. Types: ID_FRONT / ID_BACK / SELFIE.

-- 1. Drop the old CHECK on ImageType (it has no fixed name, so find it).
DECLARE @constraintName SYSNAME;

SELECT TOP (1) @constraintName = name
FROM sys.check_constraints
WHERE parent_object_id = OBJECT_ID(N'dbo.IdentityVerificationImages')
  AND definition LIKE N'%ImageType%';

IF @constraintName IS NOT NULL
BEGIN
    DECLARE @sql NVARCHAR(MAX) =
        N'ALTER TABLE dbo.IdentityVerificationImages DROP CONSTRAINT '
        + QUOTENAME(@constraintName);
EXEC sys.sp_executesql @sql;
END;

-- 2. Nothing was uploaded yet; remove any test rows.
DELETE FROM dbo.IdentityVerificationImages;

-- 3. The new allowed types.
ALTER TABLE dbo.IdentityVerificationImages
    ADD CONSTRAINT CK_IdentityVerificationImages_ImageType
        CHECK (ImageType IN ('ID_FRONT', 'ID_BACK', 'SELFIE'));

-- 4. The container is private, so a URL is useless without a key: keep only the name.
ALTER TABLE dbo.IdentityVerificationImages DROP COLUMN BlobUrl;