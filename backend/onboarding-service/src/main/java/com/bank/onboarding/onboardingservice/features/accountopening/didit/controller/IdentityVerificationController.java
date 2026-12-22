
package com.bank.onboarding.onboardingservice.features.accountopening.didit.controller;

import com.bank.onboarding.onboardingservice.features.accountopening.didit.dto.response.StartIdentityVerificationResponse;
import com.bank.onboarding.onboardingservice.features.accountopening.didit.service.DiditIntegrationService;

import com.bank.onboarding.onboardingservice.features.accountopening.dto.response.IdentityVerificationStatusResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.bank.onboarding.onboardingservice.features.accountopening.controller.AccountOpeningController.ACCESS_TOKEN_HEADER;

@RestController
@RequestMapping("/api/v1/onboarding/applications/{journeyKey}/identity-verification")
@RequiredArgsConstructor
public class IdentityVerificationController {

    private final DiditIntegrationService diditIntegrationService;

    @PostMapping("/session")
    public StartIdentityVerificationResponse startVerification(
            @PathVariable UUID journeyKey,

            @RequestHeader(
                    name = ACCESS_TOKEN_HEADER,
                    required = false
            )
            String accessToken) {

        return diditIntegrationService.startVerification(
                journeyKey,
                accessToken
        );
    }

    @GetMapping("/status")
    public ResponseEntity<IdentityVerificationStatusResponse> checkStatus(
            @PathVariable UUID journeyKey,

            @RequestHeader(
                    name = ACCESS_TOKEN_HEADER,
                    required = false
            )
            String accessToken) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(diditIntegrationService.checkStatus(
                        journeyKey,
                        accessToken
                ));
    }
}
