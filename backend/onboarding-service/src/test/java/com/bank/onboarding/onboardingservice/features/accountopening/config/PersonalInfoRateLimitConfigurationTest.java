package com.bank.onboarding.onboardingservice.features.accountopening.config;

import com.bank.onboarding.onboardingservice.features.accountopening.controller.AccountOpeningController;
import com.bank.onboarding.onboardingservice.features.accountopening.resume.ResumeOtpRequestLimiter;
import com.bank.onboarding.onboardingservice.features.accountopening.service.AccountOpeningService;
import com.bank.onboarding.onboardingservice.features.accountopening.service.ResumeOtpService;
import com.bank.onboarding.onboardingservice.shared.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Real URL mappings and real interceptors, no database
class PersonalInfoRateLimitConfigurationTest {

    private static final String BASE = "/api/v1/onboarding/applications";

    @EnableWebMvc
    static class WebConfig {
        @Bean
        AccountOpeningService accountOpeningService() {
            return mock(AccountOpeningService.class);
        }

        @Bean
        ResumeOtpService resumeOtpService() {
            return mock(ResumeOtpService.class);
        }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(WebConfig.class, AccountOpeningController.class, GlobalExceptionHandler.class,
                ResumeOtpRequestLimiter.class, PersonalInfoRateLimitConfiguration.class);
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void blocksTheEleventhCreateFromTheSameIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(from("192.0.2.10", post(BASE))).andExpect(status().isBadRequest());
        }

        mvc.perform(from("192.0.2.10", post(BASE)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(60030));
        mvc.perform(from("192.0.2.11", post(BASE))).andExpect(status().isBadRequest());
    }

    @Test
    void countsUpdatesTogetherEvenWhenTheJourneyKeyChanges() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(from("192.0.2.10", put(BASE + "/" + UUID.randomUUID() + "/personal-info")))
                    .andExpect(status().isBadRequest());
        }

        mvc.perform(from("192.0.2.10", put(BASE + "/" + UUID.randomUUID() + "/personal-info")))
                .andExpect(status().isTooManyRequests());
        // Reading an application is not limited
        mvc.perform(from("192.0.2.10", get(BASE + "/" + UUID.randomUUID()))).andExpect(status().isOk());
    }

    // An empty body fails validation (400), so 400 means "the limiter let it pass"
    private static MockHttpServletRequestBuilder from(String ip, MockHttpServletRequestBuilder request) {
        return request.contentType(MediaType.APPLICATION_JSON).content("{}").with(r -> {
            r.setRemoteAddr(ip);
            return r;
        });
    }
}
