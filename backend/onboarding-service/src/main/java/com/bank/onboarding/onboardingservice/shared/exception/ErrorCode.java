package com.bank.onboarding.onboardingservice.shared.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {


        // ---------- Technical errors (4xxxx / 5xxxx) ----------
    VALIDATION_FAILED(40001, HttpStatus.BAD_REQUEST,
                "One or more fields are invalid"),
    MALFORMED_REQUEST(40002, HttpStatus.BAD_REQUEST,
                "The request is malformed or has an invalid value"),
    ENDPOINT_NOT_FOUND(40401, HttpStatus.NOT_FOUND,
            "The requested endpoint does not exist"),
    METHOD_NOT_ALLOWED(40501, HttpStatus.METHOD_NOT_ALLOWED,
            "This HTTP method is not supported for this endpoint"),
    UNSUPPORTED_MEDIA_TYPE(41501, HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "Content type must be application/json"),
    INTERNAL_ERROR(50000, HttpStatus.INTERNAL_SERVER_ERROR,
                "Something went wrong. Please try again later"),

        // ---------- Business errors (6xxxx, same numbers as the old procedures) ----------
    MINIMUM_AGE_NOT_MET(60001, HttpStatus.UNPROCESSABLE_CONTENT,
            "Minimum age to open an account is 21 years"),
    DUPLICATE_OPEN_APPLICATION(60002, HttpStatus.CONFLICT,
            "An open application already exists for this ID number"),
    APPLICATION_NOT_FOUND(60003, HttpStatus.NOT_FOUND,
            "Application not found or invalid session token"),
    PERSONAL_INFO_NOT_EDITABLE(60004, HttpStatus.CONFLICT,
            "Personal data cannot be updated in the application's current status"),
    APPLICATION_NOT_READY_FOR_SUBMIT(60007, HttpStatus.CONFLICT,
            "Cannot submit the application before identity verification is complete"),
    TERMS_NOT_ACCEPTED(60008, HttpStatus.BAD_REQUEST,
            "The privacy policy must be accepted"),
    OTP_SEND_NOT_ALLOWED(60012, HttpStatus.CONFLICT,
            "Cannot send a verification code in the application's current status"),
    OTP_RESEND_TOO_SOON(60013, HttpStatus.TOO_MANY_REQUESTS,
            "Please wait a minute before requesting a new code"),
    OTP_NOT_FOUND(60014, HttpStatus.CONFLICT,
            "No active verification code for this application"),
    OTP_EXPIRED_OR_LOCKED(60015, HttpStatus.UNPROCESSABLE_CONTENT,
            "The code has expired or the maximum number of attempts was exceeded; please request a new code"),

    // ---------- Step 2: new codes (not in the old procedures) ----------
    OTP_INVALID(60017, HttpStatus.UNPROCESSABLE_CONTENT,
            "The verification code is incorrect"),
    OTP_RESEND_LIMIT_REACHED(60018, HttpStatus.TOO_MANY_REQUESTS,
            "You have reached the maximum number of code requests"),

    // ---------- Step 3: identity verification ----------
    IDENTITY_VERIFICATION_NOT_STARTED(60020, HttpStatus.CONFLICT,
            "Identity verification has not been started for this application"),
    IDENTITY_PROVIDER_UNAVAILABLE(50302, HttpStatus.SERVICE_UNAVAILABLE,
            "The identity verification service is not available right now. Please try again later"),
    EMAIL_NOT_VERIFIED(60021, HttpStatus.CONFLICT,
            "Email verification must be completed first"),
    IDENTITY_VERIFICATION_IN_PROGRESS(60022, HttpStatus.CONFLICT,
            "Your previous identity verification is still being processed. Please check its status first"),
    IDENTITY_VERIFICATION_NOT_ALLOWED(60023, HttpStatus.CONFLICT,
            "Identity verification cannot be started in the current application status"),
    APPLICATION_NOT_SUBMITTED(60024, HttpStatus.CONFLICT,
            "This application has not been submitted yet"),
    TRACKING_NOT_FOUND(60025, HttpStatus.NOT_FOUND,
            "We couldn't find an application with these details"),
    TOO_MANY_TRACKING_ATTEMPTS(60026, HttpStatus.TOO_MANY_REQUESTS,
            "Too many attempts. Please try again in 15 minutes"),
    RESUME_REQUEST_RATE_LIMITED(60027, HttpStatus.TOO_MANY_REQUESTS,
            "Too many resume requests. Please try again in 15 minutes"),
    RESUME_OTP_INVALID(60028, HttpStatus.UNPROCESSABLE_CONTENT,
            "The resume code is invalid or expired"),
    RESUME_VERIFICATION_RATE_LIMITED(60029, HttpStatus.TOO_MANY_REQUESTS,
            "Too many resume verification attempts. Please try again in 15 minutes"),
    APPLICATION_RATE_LIMITED(60030, HttpStatus.TOO_MANY_REQUESTS,
            "Too many attempts. Please try again in 15 minutes"),
    EMAIL_SEND_FAILED(50301, HttpStatus.SERVICE_UNAVAILABLE,
            "We could not send the verification email. Please try again later");

    private final int code;
    private final HttpStatus httpStatus;
    private final String defaultMessage;

    ErrorCode(int code, HttpStatus httpStatus, String defaultMessage) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

}