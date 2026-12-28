package com.bank.onboarding.onboardingservice.features.accountopening.resume;

import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class ResumeOtpRequestRateLimitConfiguration implements WebMvcConfigurer {

    private static final String RESUME_REQUEST_PATH =
            "/api/v1/onboarding/applications/resume/request";
    private static final String RESUME_VERIFY_PATH =
            "/api/v1/onboarding/applications/resume/verify";

    private final ResumeOtpRequestLimiter requestLimiter;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    Object handler
            ) {
                if (!"POST".equals(request.getMethod())) {
                    return true;
                }
                String endpoint = request.getServletPath();
                if (!requestLimiter.allowRequest(request.getRemoteAddr(), endpoint)) {
                    ErrorCode errorCode = RESUME_VERIFY_PATH.equals(endpoint)
                            ? ErrorCode.RESUME_VERIFICATION_RATE_LIMITED
                            : ErrorCode.RESUME_REQUEST_RATE_LIMITED;
                    throw new BusinessException(errorCode);
                }
                return true;
            }
        }).addPathPatterns(RESUME_REQUEST_PATH, RESUME_VERIFY_PATH);
    }
}
