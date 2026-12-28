# NovaBank Onboarding Service: API Endpoints

All endpoints of the "Open an Account" journey. Today `onboarding-service` is the only service with endpoints
(`auth-service` has only the empty Spring Boot app; the other service folders have no code yet).

| | |
|---|---|
| **Base URL (local)** | `http://localhost:8080` |
| **From the frontend** | `/api/v1/...` (Vite proxies `/api` → `http://localhost:8080`) |
| **Content type** | `application/json` |
| **Access token header** | `X-Access-Token: <accessToken>` |

## How access works

| Who | Proof | Used by |
|---|---|---|
| Applicant during registration (steps 1–4) | `journeyKey` in the URL + `X-Access-Token` header, both returned by **Create application** | All `/{journeyKey}/...` endpoints |
| Anyone tracking later (email link, landing page) | Application number + email in the body | `POST /track` |

A wrong `journeyKey` **or** a wrong token always gives the same error (**404 / 60003**), so nobody can learn which part was wrong.

## Overview

| # | Method | Path | Token | Step |
|---|---|---|---|---|
| 1 | `POST` | `/api/v1/onboarding/applications` | – | 1: Create application |
| 2 | `PUT` | `/api/v1/onboarding/applications/{journeyKey}/personal-info` | ✅ | 1: Edit personal info |
| 3 | `GET` | `/api/v1/onboarding/applications/{journeyKey}` | ✅ | Any: Read saved data + step 2 state |
| 4 | `POST` | `/api/v1/onboarding/applications/{journeyKey}/email-verification/verify` | ✅ | 2: Verify email code |
| 5 | `POST` | `/api/v1/onboarding/applications/{journeyKey}/email-verification/resend` | ✅ | 2: Resend email code |
| 6 | `POST` | `/api/v1/onboarding/applications/{journeyKey}/identity-verification/session` | ✅ | 3: Start Didit session |
| 7 | `GET` | `/api/v1/onboarding/applications/{journeyKey}/identity-verification/status` | ✅ | 3: Check Didit result |
| 8 | `POST` | `/api/v1/onboarding/applications/{journeyKey}/submit` | ✅ | 4: Submit application |
| 9 | `GET` | `/api/v1/onboarding/applications/{journeyKey}/tracking` | ✅ | Status page right after submit |
| 10 | `POST` | `/api/v1/onboarding/applications/track` | – | Status page: number + email |
| 11 | `POST` | `/api/v1/onboarding/applications/resume/request` | – | Request a code to continue an application |
| 12 | `POST` | `/api/v1/onboarding/applications/resume/verify` | – | Verify the resume code and issue a new token |

---

## Step 1: Personal information

### 1. Create application
`POST /api/v1/onboarding/applications` · no token · **201 Created**

Creates the application and emails a 6-digit code.

**Body**
```json
{
  "firstName": "Mai",
  "lastName": "Farah",
  "birthDate": "1998-05-14",
  "nationalId": "29805140100000",
  "phone": "01012345678",
  "email": "user@example.com"
}
```

| Field | Rules |
|---|---|
| `firstName`, `lastName` | Required, 2–50 letters (spaces, `'` and `-` allowed) |
| `birthDate` | Required, in the past, age at least 21, must match the National ID |
| `nationalId` | Required, valid 14-digit Egyptian National ID |
| `phone` | Required, Egyptian mobile `01[0125]` + 8 digits |
| `email` | Required, valid, at most 100 characters |

**Response**
```json
{
  "journeyKey": "c6420b50-c7f9-4e5f-976a-0b6c8478e9a6",
  "accessToken": "<keep it in memory only>",
  "status": "EmailPendingVerification",
  "currentStep": 2
}
```

**Errors:** 400 / 40001 (field errors) · 422 / 60001 (under 21) · 409 / 60002 (open application for this ID) · 429 / 60030 (more than 10 requests from the same IP in 15 minutes) · 503 / 50301 (email could not be sent)

### 2. Edit personal info
`PUT /api/v1/onboarding/applications/{journeyKey}/personal-info` · token · **200**

Same body as **Create**. If the email changes, email verification starts again and a new code is sent. The 60-second cooldown and the resend limit still apply; if either one refuses, nothing is saved.

**Response**
```json
{
  "journeyKey": "c6420b50-...",
  "status": "EmailPendingVerification",
  "currentStep": 2,
  "emailVerificationRequired": true,
  "otpSent": true
}
```

**Errors:** 400 / 40001 · 404 / 60003 · 409 / 60004 (locked after identity verification) · 409 / 60002 · 429 / 60013 (wait 1 minute) · 429 / 60018 (resend limit reached) · 429 / 60030 (more than 10 requests from the same IP in 15 minutes) · 503 / 50301

### 3. Read application
`GET /api/v1/onboarding/applications/{journeyKey}` · token · **200** · `Cache-Control: no-store`

What the database has now: step 1 data and the live step 2 state.

**Response**
```json
{
  "journeyKey": "c6420b50-...",
  "applicationRef": null,
  "status": "EmailPendingVerification",
  "currentStep": 2,
  "firstName": "Mai",
  "lastName": "Farah",
  "birthDate": "1998-05-14",
  "nationality": "EG",
  "nationalId": "29805140100000",
  "phone": "01012345678",
  "email": "user@example.com",
  "maskedEmail": "u***@example.com",
  "emailVerification": {
    "verified": false,
    "expiresInSeconds": 540,
    "resendAvailableInSeconds": 0,
    "remainingResends": 4,
    "remainingAttempts": 5
  }
}
```

**Errors:** 404 / 60003

---

## Step 2: Email verification

### 4. Verify email code
`POST /api/v1/onboarding/applications/{journeyKey}/email-verification/verify` · token · **200**

**Body**
```json
{ "code": "123456" }
```

**Response**
```json
{
  "journeyKey": "c6420b50-...",
  "status": "EmailVerified",
  "currentStep": 3,
  "emailVerificationRequired": false,
  "otpSent": false
}
```

**Errors:** 400 / 40001 (not 6 digits) · 404 / 60003 · 409 / 60014 (no active code) · 422 / 60017 (wrong code) · 422 / 60015 (expired or too many attempts → press Resend)

### 5. Resend email code
`POST /api/v1/onboarding/applications/{journeyKey}/email-verification/resend` · token · no body · **200**

**Response**
```json
{
  "journeyKey": "c6420b50-...",
  "status": "EmailPendingVerification",
  "currentStep": 2,
  "expiresInSeconds": 600,
  "resendAvailableInSeconds": 60,
  "remainingResends": 3
}
```

**Errors:** 404 / 60003 · 409 / 60012 (not allowed in this status) · 429 / 60013 (wait 1 minute) · 429 / 60018 (resend limit reached) · 503 / 50301

Code rules: 6 digits, valid 10 minutes, 5 attempts, 1 minute between resends, 5 resends at most.

---

## Step 3: Identity verification (Didit)

### 6. Start Didit session
`POST /api/v1/onboarding/applications/{journeyKey}/identity-verification/session` · token · no body · **200**

**Response**
```json
{
  "sessionId": "3f1c...",
  "verificationUrl": "https://verify.didit.me/session/...",
  "providerStatus": "Not Started"
}
```
The frontend opens `verificationUrl` in a new tab, then polls **Check Didit result**.

**Errors:** 404 / 60003 · 409 / 60021 (email not verified) · 409 / 60022 (previous check still processing) · 409 / 60023 (not allowed in this status) · 503 / 50302 (Didit not available)

### 7. Check Didit result
`GET /api/v1/onboarding/applications/{journeyKey}/identity-verification/status` · token · **200** · `Cache-Control: no-store`

Asks Didit for the latest decision. On a final decision it updates the application and saves the ID front, ID back and selfie images to Azure Blob.

**Response**
```json
{
  "sessionId": "3f1c...",
  "providerStatus": "Approved",
  "applicationStatus": "Verified",
  "finished": true
}
```

| `providerStatus` | `applicationStatus` |
|---|---|
| `Approved` | `Verified` |
| `Declined`, `Abandoned`, `Expired`, `Kyc Expired` | `VerificationFailed` |
| `Not Started`, `In Progress`, `In Review`, ... | `VerificationPending` (`finished: false`) |

**Errors:** 404 / 60003 · 409 / 60020 (not started) · 503 / 50302

---

## Step 4: Submit

### 8. Submit application
`POST /api/v1/onboarding/applications/{journeyKey}/submit` · token · **200**

Creates the application number, saves the consent (privacy notice version from the server, marketing consent `false`), sets `PENDING_REVIEW` and, after the save, emails "We received your application" with a tracking link.

**Body**
```json
{ "termsAccepted": true }
```

**Response**
```json
{
  "applicationRef": "APP-100002",
  "status": "PENDING_REVIEW",
  "submittedDate": "2026-12-21T21:29:05.3338587"
}
```

Calling it again for an application that is already submitted returns the **same** number and sends **no** second email.

**Errors:** 400 / 40001 (`termsAccepted` missing) · 400 / 60008 (`termsAccepted` false) · 404 / 60003 · 409 / 60007 (identity not verified)

---

## Tracking (status page)

Both tracking endpoints return the same response. It never includes the email, ID number or phone.

```json
{
  "applicationRef": "APP-100002",
  "firstName": "Mai",
  "stage": "UNDER_REVIEW",
  "submittedDate": "2026-12-21T21:29:05.333",
  "lastUpdated": "2026-12-21T21:29:05.333",
  "timeline": [
    { "step": "SUBMITTED",      "state": "DONE",     "date": "2026-12-21T21:29:05.333" },
    { "step": "UNDER_REVIEW",   "state": "CURRENT",  "date": "2026-12-21T21:29:05.333" },
    { "step": "DECISION",       "state": "UPCOMING", "date": null },
    { "step": "ACCOUNT_OPENED", "state": "UPCOMING", "date": null }
  ]
}
```

| Internal status | `stage` | Timeline |
|---|---|---|
| `PENDING_REVIEW`, `ComplianceReview` | `UNDER_REVIEW` | DONE · CURRENT · UPCOMING · UPCOMING |
| `Submitted` (employee approved) | `APPROVED` | DONE · DONE · DONE · CURRENT |
| `Completed` | `ACCOUNT_OPENED` | DONE · DONE · DONE · DONE |
| `Rejected` | `NOT_APPROVED` | DONE · DONE · FAILED (no 4th step) |

`state` values: `DONE`, `CURRENT`, `UPCOMING`, `FAILED`.

### 9. Tracking right after submit
`GET /api/v1/onboarding/applications/{journeyKey}/tracking` · token · **200** · `Cache-Control: no-store`

Used by the status page in the same browser tab right after Submit, so no email is needed.

**Errors:** 404 / 60003 · 409 / 60024 (not submitted yet)

### 10. Track by number + email
`POST /api/v1/onboarding/applications/track` · no token · **200** · `Cache-Control: no-store`

Used from the email link and the landing page "Track application" button.

**Body**
```json
{ "applicationRef": "APP-100002", "email": "user@example.com" }
```

| Field | Rules |
|---|---|
| `applicationRef` | Required, `APP-` + 6–10 digits (capitals or not) |
| `email` | Required, valid, at most 100 characters (capitals or not) |

**Errors:** 400 / 40001 · 404 / 60025 (wrong number **or** wrong email, same answer for both) · 429 / 60026 (5 failed tries from the same IP in 15 minutes)

---

## Continue an application

### Request a resume code
`POST /api/v1/onboarding/applications/resume/request` · no token · **202 Accepted** · `Cache-Control: no-store`

**Body**
```json
{ "nationalId": "29805140100000" }
```

The response is the same whether an eligible application exists, the request is cooling down, or the resend limit has been reached. This avoids revealing whether a National ID has an application. If eligible, the code is queued for delivery to the email already on file.

**Response**
```json
{
  "message": "If an eligible application exists, a verification code will be sent to the email address on file."
}
```

**Errors:** 400 / 40001 (invalid National ID) · 429 / 60027 (more than 5 requests from the same IP in 15 minutes)

The IP limit is held in memory and therefore applies to one service instance; a multi-instance deployment needs a shared API-gateway or distributed limit.

### Verify a resume code
`POST /api/v1/onboarding/applications/resume/verify` · no token · **200** · `Cache-Control: no-store`

**Body**
```json
{
  "nationalId": "29805140100000",
  "code": "123456"
}
```

**Response**
```json
{
  "journeyKey": "c6420b50-c7f9-4e5f-976a-0b6c8478e9a6",
  "accessToken": "<keep it in memory only>",
  "status": "EmailVerified",
  "currentStep": 3
}
```

A successful verification issues a new access token and replaces its stored hash, invalidating the previous token. The code is one-use. `VERIFIED` applications can continue to the review/submit step; `MANUAL_REVIEW` and submitted or closed applications are not eligible.

**Errors:** 400 / 40001 (invalid National ID or code format) · 422 / 60028 (unknown application, wrong/expired code, or exhausted attempts; same response) · 429 / 60029 (more than 5 verification requests from the same IP in 15 minutes). The application also allows at most 5 code attempts.

---

## Error format

Every error has the same body:

```json
{
  "status": 409,
  "code": 60007,
  "error": "APPLICATION_NOT_READY_FOR_SUBMIT",
  "message": "Cannot submit the application before identity verification is complete",
  "path": "/api/v1/onboarding/applications/c6420b50-.../submit",
  "timestamp": "2026-12-21T19:10:59.816Z",
  "fieldErrors": []
}
```

For **40001**, `fieldErrors` lists each bad field:
```json
"fieldErrors": [ { "field": "email", "message": "Please enter a valid email address" } ]
```

## Error codes

| Code | HTTP | Name | Message |
|---|---|---|---|
| 40001 | 400 | VALIDATION_FAILED | One or more fields are invalid |
| 40002 | 400 | MALFORMED_REQUEST | The request is malformed or has an invalid value |
| 40401 | 404 | ENDPOINT_NOT_FOUND | The requested endpoint does not exist |
| 40501 | 405 | METHOD_NOT_ALLOWED | This HTTP method is not supported for this endpoint |
| 41501 | 415 | UNSUPPORTED_MEDIA_TYPE | Content type must be application/json |
| 50000 | 500 | INTERNAL_ERROR | Something went wrong. Please try again later |
| 50301 | 503 | EMAIL_SEND_FAILED | We could not send the verification email. Please try again later |
| 50302 | 503 | IDENTITY_PROVIDER_UNAVAILABLE | The identity verification service is not available right now |
| 60001 | 422 | MINIMUM_AGE_NOT_MET | Minimum age to open an account is 21 years |
| 60002 | 409 | DUPLICATE_OPEN_APPLICATION | An open application already exists for this ID number |
| 60003 | 404 | APPLICATION_NOT_FOUND | Application not found or invalid session token |
| 60004 | 409 | PERSONAL_INFO_NOT_EDITABLE | Personal data cannot be updated in the application's current status |
| 60007 | 409 | APPLICATION_NOT_READY_FOR_SUBMIT | Cannot submit the application before identity verification is complete |
| 60008 | 400 | TERMS_NOT_ACCEPTED | The privacy policy must be accepted |
| 60012 | 409 | OTP_SEND_NOT_ALLOWED | Cannot send a verification code in the application's current status |
| 60013 | 429 | OTP_RESEND_TOO_SOON | Please wait a minute before requesting a new code |
| 60014 | 409 | OTP_NOT_FOUND | No active verification code for this application |
| 60015 | 422 | OTP_EXPIRED_OR_LOCKED | The code has expired or the maximum number of attempts was exceeded |
| 60017 | 422 | OTP_INVALID | The verification code is incorrect |
| 60018 | 429 | OTP_RESEND_LIMIT_REACHED | You have reached the maximum number of code requests |
| 60020 | 409 | IDENTITY_VERIFICATION_NOT_STARTED | Identity verification has not been started for this application |
| 60021 | 409 | EMAIL_NOT_VERIFIED | Email verification must be completed first |
| 60022 | 409 | IDENTITY_VERIFICATION_IN_PROGRESS | Your previous identity verification is still being processed |
| 60023 | 409 | IDENTITY_VERIFICATION_NOT_ALLOWED | Identity verification cannot be started in the current application status |
| 60024 | 409 | APPLICATION_NOT_SUBMITTED | This application has not been submitted yet |
| 60025 | 404 | TRACKING_NOT_FOUND | We couldn't find an application with these details |
| 60026 | 429 | TOO_MANY_TRACKING_ATTEMPTS | Too many attempts. Please try again in 15 minutes |
| 60027 | 429 | RESUME_REQUEST_RATE_LIMITED | Too many resume requests. Please try again in 15 minutes |
| 60028 | 422 | RESUME_OTP_INVALID | The resume code is invalid or expired |
| 60029 | 429 | RESUME_VERIFICATION_RATE_LIMITED | Too many resume verification attempts. Please try again in 15 minutes |
| 60030 | 429 | APPLICATION_RATE_LIMITED | Too many attempts. Please try again in 15 minutes |

## Application status flow

```
Draft → EmailPendingVerification → EmailVerified → VerificationPending
      → Verified ──Submit──► PENDING_REVIEW ──employee──► Submitted → Completed
      → VerificationFailed                              └► Rejected
```
