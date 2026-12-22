package com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DiditCreateSessionResponse(

        @JsonProperty("session_id")
        String sessionId,

        String url,

        String status,

        @JsonProperty("workflow_id")
        String workflowId,

        @JsonProperty("vendor_data")
        String vendorData

) {
}
