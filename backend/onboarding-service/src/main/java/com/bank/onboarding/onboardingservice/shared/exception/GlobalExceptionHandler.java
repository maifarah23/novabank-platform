package com.bank.onboarding.onboardingservice.shared.exception;

import com.bank.onboarding.onboardingservice.shared.response.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 6xxxx: a bank rule said no (duplicate, not found, not editable...)
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException ex, HttpServletRequest request) {
        ErrorCode errorCode = ex.getErrorCode();
        log.info("Business rule rejected request: code={} path={}", errorCode.getCode(), request.getRequestURI());
        return build(ApiError.of(errorCode, ex.getMessage(), request.getRequestURI()));
    }

    // 40001: @Valid failed on the request body (age, national ID, email...)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ApiError.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiError.FieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        return build(ApiError.validation(fieldErrors, request.getRequestURI()));
    }

    // 40002: broken JSON, or a wrong value type (e.g. "dateOfBirth": "abc")
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return build(ApiError.of(ErrorCode.MALFORMED_REQUEST, request.getRequestURI()));
    }

    // 40002: wrong value in the URL (e.g. journeyKey is not a UUID)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return build(ApiError.of(ErrorCode.MALFORMED_REQUEST,
                "Invalid value for '" + ex.getName() + "'", request.getRequestURI()));
    }

    // 404: URL does not exist
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NoResourceFoundException ex, HttpServletRequest request) {
        return build(ApiError.of(ErrorCode.ENDPOINT_NOT_FOUND, request.getRequestURI()));
    }

    // 405: wrong HTTP method (e.g. DELETE on create)
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return build(ApiError.of(ErrorCode.METHOD_NOT_ALLOWED, request.getRequestURI()));
    }

    // 415: body is not JSON
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return build(ApiError.of(ErrorCode.UNSUPPORTED_MEDIA_TYPE, request.getRequestURI()));
    }


    // 50000: anything we did not expect — log it fully, but never show details to the user
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {}", request.getRequestURI(), ex);
        return build(ApiError.of(ErrorCode.INTERNAL_ERROR, request.getRequestURI()));
    }

    private ResponseEntity<ApiError> build(ApiError body) {
        return ResponseEntity.status(body.status()).body(body);
    }
}