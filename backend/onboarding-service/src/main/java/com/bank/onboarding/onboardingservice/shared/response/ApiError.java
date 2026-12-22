package com.bank.onboarding.onboardingservice.shared.response;

import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        int status,
        int code,
        String error,
        String message,
        String path,
        Instant timestamp,
        List<FieldError> fieldErrors
) {

    public record FieldError(String field, String message) {
    }

    public static ApiError of(ErrorCode errorCode, String message, String path) {
        return new ApiError(
                errorCode.getHttpStatus().value(),
                errorCode.getCode(),
                errorCode.name(),
                message,
                path,
                Instant.now(),
                List.of());
    }

    public static ApiError of(ErrorCode errorCode, String path) {
        return of(errorCode, errorCode.getDefaultMessage(), path);
    }

    public static ApiError validation(List<FieldError> fieldErrors, String path) {
        ErrorCode errorCode = ErrorCode.VALIDATION_FAILED;
        return new ApiError(
                errorCode.getHttpStatus().value(),
                errorCode.getCode(),
                errorCode.name(),
                errorCode.getDefaultMessage(),
                path,
                Instant.now(),
                fieldErrors);
    }
}