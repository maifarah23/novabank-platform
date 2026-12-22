package com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response;

import com.bank.onboarding.onboardingservice.features.accountopening.enums.IdentityImageType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DiditDecisionResponse(

        @JsonProperty("session_id")
        String sessionId,

        String status,

        @JsonProperty("vendor_data")
        String vendorData,

        @JsonProperty("id_verifications")
        List<IdVerification> idVerifications,

        @JsonProperty("liveness_checks")
        List<LivenessCheck> livenessChecks

) {

        // ID card images (short-lived links).
        @JsonIgnoreProperties(ignoreUnknown = true)
        public record IdVerification(

                @JsonProperty("front_image")
                String frontImage,

                @JsonProperty("back_image")
                String backImage

        ) {
        }

        // Selfie from the liveness check (short-lived link).
        @JsonIgnoreProperties(ignoreUnknown = true)
        public record LivenessCheck(

                @JsonProperty("reference_image")
                String referenceImage

        ) {
        }

        // The links we keep, by type. A missing link is left out.
        public Map<IdentityImageType, String> imageLinks() {

                Map<IdentityImageType, String> links = new EnumMap<>(IdentityImageType.class);

                IdVerification id = first(idVerifications);
                if (id != null) {
                        putIfPresent(links, IdentityImageType.ID_FRONT, id.frontImage());
                        putIfPresent(links, IdentityImageType.ID_BACK, id.backImage());
                }

                LivenessCheck liveness = first(livenessChecks);
                if (liveness != null) {
                        putIfPresent(links, IdentityImageType.SELFIE, liveness.referenceImage());
                }

                return links;
        }

        private static <T> T first(List<T> items) {
                return (items == null || items.isEmpty()) ? null : items.get(0);
        }

        private static void putIfPresent(Map<IdentityImageType, String> links,
                                         IdentityImageType type,
                                         String url) {
                if (url != null && !url.isBlank()) {
                        links.put(type, url);
                }
        }
}