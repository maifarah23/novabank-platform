package com.bank.onboarding.onboardingservice.features.accountopening.resume;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResumeOtpRequestLimiterTest {

    @Test
    void allowsFiveRequestsThenBlocksFurtherRequestsFromTheSameClient() {
        ResumeOtpRequestLimiter limiter = new ResumeOtpRequestLimiter();
        String endpoint = "/resume/request";

        for (int request = 0; request < 5; request++) {
            assertTrue(limiter.allowRequest("192.0.2.10", endpoint));
        }

        assertFalse(limiter.allowRequest("192.0.2.10", endpoint));
        assertTrue(limiter.allowRequest("192.0.2.11", endpoint));
        assertTrue(limiter.allowRequest("192.0.2.10", "/resume/verify"));
    }
}
