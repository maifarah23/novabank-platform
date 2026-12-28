import { apiClient } from "../../../shared/api/apiClient";

const APPLICATIONS = "/onboarding/applications";

// Adds the access token header that the backend needs (X-Access-Token)
const withToken = (accessToken) => ({
  headers: { "X-Access-Token": accessToken },
});

// Form values → backend PersonalInfoRequest (same field names)
function toPersonalInfoPayload(formData) {
  return {
    firstName: formData.firstName.trim(),
    lastName: formData.lastName.trim(),
    birthDate: formData.birthDate,
    nationalId: formData.nationalId.trim(),
    phone: formData.phone.trim(),
    email: formData.email.trim().toLowerCase(),
  };
}

// First (step1) "Next": create the draft + backend sends the OTP email
// → { journeyKey, accessToken, status, currentStep }
export async function createApplication(formData) {
  const { data } = await apiClient.post(
    APPLICATIONS,
    toPersonalInfoPayload(formData),
  );
  return data;
}

export async function updatePersonalInfo(journeyKey, accessToken, formData) {
  const { data } = await apiClient.put(
    `${APPLICATIONS}/${journeyKey}/personal-info`,
    toPersonalInfoPayload(formData),
    withToken(accessToken),
  );
  return data;
}

// ---------- Step 2 ----------

// "Verify email" → { journeyKey, status: "EmailVerified", currentStep: 3, ... }
export async function verifyEmailCode(journeyKey, accessToken, code) {
  const { data } = await apiClient.post(
    `${APPLICATIONS}/${journeyKey}/email-verification/verify`,
    { code },
    withToken(accessToken),
  );
  return data;
}

// "Resend code" → { expiresInSeconds, resendAvailableInSeconds, remainingResends, ... }
export async function resendEmailCode(journeyKey, accessToken) {
  const { data } = await apiClient.post(
    `${APPLICATIONS}/${journeyKey}/email-verification/resend`,
    null,
    withToken(accessToken),
  );
  return data;
}

// ---------- Read (B1) ----------

// What the DB has now: step-1 data, maskedEmail, status, currentStep,
// emailVerification { verified, expiresInSeconds, resendAvailableInSeconds,
//                     remainingResends, remainingAttempts }
export async function getApplication(journeyKey, accessToken) {
  const { data } = await apiClient.get(
    `${APPLICATIONS}/${journeyKey}`,
    withToken(accessToken),
  );
  return data;
}



// ---------- Step 3: identity verification ----------

// Create a Didit session after email verification.
// → { sessionId, verificationUrl, providerStatus }
export async function startIdentityVerification(journeyKey, accessToken) {
  const { data } = await apiClient.post(
    `${APPLICATIONS}/${journeyKey}/identity-verification/session`,
    null,
    withToken(accessToken),
  );
  return data;
}

// Ask our backend for the latest Didit result and application status.
// → { sessionId, providerStatus, applicationStatus, finished }
export async function getIdentityVerificationStatus(journeyKey, accessToken) {
  const { data } = await apiClient.get(
    `${APPLICATIONS}/${journeyKey}/identity-verification/status`,
    withToken(accessToken),
  );
  return data;
}

// ---------- Step 4: submit ----------

// "Submit" → { applicationRef: "APP-100003", status: "PENDING_REVIEW", submittedDate }
export async function submitApplication(journeyKey, accessToken, termsAccepted) {
  const { data } = await apiClient.post(
    `${APPLICATIONS}/${journeyKey}/submit`,
    { termsAccepted },
    withToken(accessToken),
  );
  return data;
}

export async function requestResumeCode(nationalId) {
  const { data } = await apiClient.post(
    `${APPLICATIONS}/resume/request`,
    { nationalId: nationalId.trim() },
  );
  return data;
}

export async function verifyResumeCode(nationalId, code) {
  const { data } = await apiClient.post(
    `${APPLICATIONS}/resume/verify`,
    {
      nationalId: nationalId.trim(),
      code: code.trim(),
    },
  );
  return data;
}


