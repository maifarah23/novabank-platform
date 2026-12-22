import { apiClient } from "../../../shared/api/apiClient";

const APPLICATIONS = "/onboarding/applications";

// Both calls return the same shape:
// { applicationRef, firstName, stage, submittedDate, lastUpdated,
//   timeline: [{ step, state, date }] }

// Right after Submit (same tab): the registration token proves who it is, no email needed
export async function getApplicationTracking(journeyKey, accessToken) {
  const { data } = await apiClient.get(`${APPLICATIONS}/${journeyKey}/tracking`, {
    headers: { "X-Access-Token": accessToken },
  });
  return data;
}

// Email link / landing page button: application number + email must match.
// POST so the email never goes into the URL
export async function trackApplication(applicationRef, email) {
  const { data } = await apiClient.post(`${APPLICATIONS}/track`, {
    applicationRef: applicationRef.trim().toUpperCase(),
    email: email.trim().toLowerCase(),
  });
  return data;
}
