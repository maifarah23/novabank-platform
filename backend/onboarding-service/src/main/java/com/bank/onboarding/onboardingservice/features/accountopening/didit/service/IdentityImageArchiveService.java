package com.bank.onboarding.onboardingservice.features.accountopening.didit.service;


import com.bank.onboarding.onboardingservice.features.accountopening.didit.client.DiditClient;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response.DiditDecisionResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.IdentityVerification;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.IdentityVerificationImage;
import com.bank.onboarding.onboardingservice.features.accountopening.entity.OnboardingApplication;
import com.bank.onboarding.onboardingservice.features.accountopening.enums.IdentityImageType;
import com.bank.onboarding.onboardingservice.features.accountopening.repository.IdentityVerificationImageRepository;
import com.bank.onboarding.onboardingservice.shared.storage.DocumentStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityImageArchiveService {
    private static final Set<String>DECISIONS_WITH_IMAGES = Set.of("Approved", "Declined");

    private final DocumentStorage documentStorage;
    private final DiditClient diditClient;
    private final IdentityVerificationImageRepository imageRepository;

    public boolean isMissingImages (IdentityVerification verification){
        return  DECISIONS_WITH_IMAGES.contains(verification.getProviderDecision())
                && imageRepository.countByVerification_VerificationId(verification.getVerificationId())
                    < IdentityImageType.values().length;
    }

    // Saves the images Didit sent that we do not have yet.
    public void archiveMissingImages(
            OnboardingApplication application,
            IdentityVerification verification,
            DiditDecisionResponse decision) {

        if (!documentStorage.isEnabled()){
            log.warn("Document storage is not configured; images of verification {} were not saved",
                    verification.getVerificationId());
            return;
           }

        for(Map.Entry <IdentityImageType,String >link : decision.imageLinks().entrySet()){

            IdentityImageType type = link.getKey();

            if (imageRepository.existsByVerification_VerificationIdAndImageType(
                    verification.getVerificationId(), type)) {
                continue;   // already saved
            }

            DiditClient.DownloadedFile file;
            String blobName;

            try {
                file = diditClient.downloadFile(link.getValue());
                blobName = blobName(application, verification, type, file.contentType());
                documentStorage.upload(blobName , file.content() , file.contentType());

            }catch (RuntimeException ex){
                log.warn("Could not save {} of verification {} ({})",
                        type, verification.getVerificationId(),
                        ex.getClass().getSimpleName());
                continue;
            }

            imageRepository.save(IdentityVerificationImage.of(
                    verification,
                    type,
                    blobName,
                    file.contentType(),
                    file.content().length
            ));

        }
    }

    private static String blobName(
            OnboardingApplication application,
            IdentityVerification verification,
            IdentityImageType type,
            String contentType
    ){
        return
                "applications/" + application.getJourneyKey()
                        + "/verifications/" + verification.getVerificationId()
                        + "/" + type.name() + "." + extension(contentType);
    }

    private static String extension(String contentType) {
        if (contentType == null) {
            return "jpg";
        }
        if (contentType.startsWith("image/png")) {
            return "png";
        }
        if (contentType.startsWith("image/webp")) {
            return "webp";
        }
        return "jpg";
    }
}
