package com.bank.onboarding.onboardingservice.features.accountopening.config;

import com.bank.onboarding.onboardingservice.features.accountopening.resume.ResumeOtpRequestLimiter;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Create and edit both send emails and both answer 60002 for a used National ID.
// Limiting them per IP slows down email bombing and National ID guessing.
@Configuration
@RequiredArgsConstructor
public class PersonalInfoRateLimitConfiguration implements WebMvcConfigurer {

    private static final int MAX_REQUESTS = 10;   // per IP in 15 minutes, for each action
    private static final String CREATE_PATH = "/api/v1/onboarding/applications";
    private static final String UPDATE_PATH = "/api/v1/onboarding/applications/*/personal-info";

    private final ResumeOtpRequestLimiter requestLimiter;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(limit("POST", "application-create")).addPathPatterns(CREATE_PATH);
        registry.addInterceptor(limit("PUT", "personal-info-update")).addPathPatterns(UPDATE_PATH);
    }

    // Fixed bucket name (not the URL), so a new journeyKey does not give a new allowance
    private HandlerInterceptor limit(String method, String bucket) {
        return new HandlerInterceptor() {
            @Override
            public boolean preHandle(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    Object handler
            ) {
                if (method.equals(request.getMethod())
                        && !requestLimiter.allowRequest(request.getRemoteAddr(), bucket, MAX_REQUESTS)) {
                    throw new BusinessException(ErrorCode.APPLICATION_RATE_LIMITED);
                }
                return true;
            }
        };
    }
}
