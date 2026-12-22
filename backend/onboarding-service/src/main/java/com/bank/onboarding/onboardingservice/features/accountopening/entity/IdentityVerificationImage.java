package com.bank.onboarding.onboardingservice.features.accountopening.entity;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.IdentityImageType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "IdentityVerificationImages", schema = "dbo")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdentityVerificationImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ImageID")
    private Integer imageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "VerificationID", nullable = false, updatable = false)
    private IdentityVerification verification;

    @Enumerated(EnumType.STRING)
    @Column(name = "ImageType", nullable = false, length = 20)
    private IdentityImageType imageType;

    // Path inside the private container, e.g. applications/{journeyKey}/verifications/12/ID_FRONT.jpg
    @Column(name = "BlobName", nullable = false, length = 300)
    private String blobName;

    @Column(name = "ContentType", nullable = false, length = 50)
    private String contentType;

    @Column(name = "SizeBytes", nullable = false)
    private Long sizeBytes;

    @Column(name = "UploadedDate", nullable = false, insertable = false, updatable = false)
    private LocalDateTime uploadedDate;

    public static IdentityVerificationImage of(
            IdentityVerification verification,
            IdentityImageType imageType,
            String blobName,
            String contentType,
            long sizeBytes
    ) {
        IdentityVerificationImage image = new IdentityVerificationImage();
        image.verification = verification;
        image.imageType = imageType;
        image.blobName = blobName;
        image.contentType = contentType;
        image.sizeBytes = sizeBytes;
        return image;
    }
}