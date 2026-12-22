package com.bank.onboarding.onboardingservice.features.accountopening.controller;

import com.bank.onboarding.onboardingservice.features.accountopening.dto.request.PersonalInfoRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationCreatedResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationDetailsResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.ApplicationProgressResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.SubmitApplicationResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.dto.request.SubmitApplicationRequest;
import com.bank.onboarding.onboardingservice.features.accountopening.service.AccountOpeningService;
import com.bank.onboarding.onboardingservice.features.accountopening.tracking.ApplicationTrackingResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;


import java.util.UUID;

@RestController
@RequestMapping("/api/v1/onboarding/applications")
@RequiredArgsConstructor
public class AccountOpeningController {

    public static final String ACCESS_TOKEN_HEADER = "X-Access-Token";

    private final AccountOpeningService accountOpeningService;

    // Step 1: first "Next" → create the application
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationCreatedResponse createApplication(@Valid @RequestBody PersonalInfoRequest request) {
        return accountOpeningService.createApplication(request);
    }

    // Step 1 again: user went back and edited the data
    @PutMapping("/{journeyKey}/personal-info")
    public ApplicationProgressResponse updatePersonalInfo(
            @PathVariable UUID journeyKey,
            @RequestHeader(name = ACCESS_TOKEN_HEADER, required = false) String accessToken,
            @Valid @RequestBody PersonalInfoRequest request) {
        return accountOpeningService.updatePersonalInfo(journeyKey, accessToken, request);
    }

    @GetMapping("/{journeyKey}")
    public ResponseEntity<ApplicationDetailsResponse> getApplication(
            @PathVariable UUID journeyKey,
            @RequestHeader(name = ACCESS_TOKEN_HEADER, required = false) String accessToken
    ){
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(accountOpeningService.getApplication(journeyKey, accessToken));
    }

    // Step 4: the Submit button on the review page
    @PostMapping("/{journeyKey}/submit")
    public SubmitApplicationResponse submitApplication(
            @PathVariable
            UUID journeyKey,
            @RequestHeader(name = ACCESS_TOKEN_HEADER, required = false)
            String accessToken,
            @Valid @RequestBody
            SubmitApplicationRequest request
    ) {
        return accountOpeningService.submitApplication(journeyKey, accessToken, request);
    }

    // Status page right after Submit (same browser, no email needed)
    @GetMapping("/{journeyKey}/tracking")
    public ResponseEntity<ApplicationTrackingResponse> getTracking(
            @PathVariable UUID journeyKey,
            @RequestHeader(name = ACCESS_TOKEN_HEADER, required = false) String accessToken) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(accountOpeningService.getTracking(journeyKey, accessToken));
    }
}