package com.bank.onboarding.onboardingservice.features.accountopening.tracking;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/onboarding/applications")
@RequiredArgsConstructor
public class ApplicationTrackingController {

    private final ApplicationTrackingService trackingService;

    // Track with application number + email (email link, landing page button)
    @PostMapping("/track")
    public ResponseEntity<ApplicationTrackingResponse> track(
            @Valid @RequestBody TrackApplicationRequest request,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(trackingService.track(request, httpRequest.getRemoteAddr()));
    }
}
