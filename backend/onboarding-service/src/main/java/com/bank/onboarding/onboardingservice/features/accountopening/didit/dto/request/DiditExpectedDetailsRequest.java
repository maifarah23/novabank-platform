
package com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.util.List;

public record DiditExpectedDetailsRequest(

        @JsonProperty("first_name")
        String firstName,

        @JsonProperty("last_name")
        String lastName,

        @JsonProperty("date_of_birth")
        LocalDate dateOfBirth,

        @JsonInclude(JsonInclude.Include.NON_NULL)
        String nationality,

        @JsonProperty("id_country")
        String idCountry,

        @JsonProperty("expected_document_types")
        List<String> expectedDocumentTypes

) {
}
