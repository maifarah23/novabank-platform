package com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.request;
import com.fasterxml.jackson.annotation.JsonProperty;

public record DiditCreateSessionRequest(

        @JsonProperty("workflow_id")
        String workflowId,

        @JsonProperty("vendor_data")
        String vendorData,

        String language,

        @JsonProperty("expected_details")
        DiditExpectedDetailsRequest expectedDetails

) {
}
