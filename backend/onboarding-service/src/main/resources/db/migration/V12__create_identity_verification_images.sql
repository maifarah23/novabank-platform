CREATE TABLE dbo.IdentityVerificationImages (
    ImageID         INT IDENTITY(1,1) PRIMARY KEY,
    VerificationID  INT NOT NULL,
    ImageType       VARCHAR(20)  NOT NULL
        CHECK (ImageType IN ('IdFront','IdBack','IdPortrait','Selfie')),
    BlobName        VARCHAR(300) NOT NULL,   -- path inside the container
    BlobUrl         VARCHAR(500) NOT NULL,   -- the link
    ContentType     VARCHAR(50)  NOT NULL,
    SizeBytes       BIGINT       NOT NULL,
    UploadedDate    DATETIME2    NOT NULL DEFAULT SYSDATETIME(),

    CONSTRAINT FK_IdentityVerificationImages_Verification
    FOREIGN KEY (VerificationID) REFERENCES dbo.IdentityVerifications(VerificationID),
    CONSTRAINT UX_IdentityVerificationImages_Type UNIQUE (VerificationID, ImageType)
);