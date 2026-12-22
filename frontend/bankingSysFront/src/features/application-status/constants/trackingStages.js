// Wording for the keys the backend sends (stage, timeline step, step state).
// The backend decides the stage; the page only decides how to say it.

export const STAGE_INFO = {
  UNDER_REVIEW: {
    label: "Under review",
    tone: "pending",
    nextTitle: "What happens next",
    nextText:
      "Our team is checking your details. This usually takes 1–2 business days. We will email you as soon as there is a decision.",
  },
  APPROVED: {
    label: "Approved",
    tone: "approved",
    nextTitle: "Good news",
    nextText:
      "Your application was approved. We are opening your account now and will email you when it is ready.",
  },
  ACCOUNT_OPENED: {
    label: "Account opened",
    tone: "approved",
    nextTitle: "Your account is ready",
    nextText:
      "Your NovaBank account is open. Check your email for how to sign in for the first time.",
  },
  NOT_APPROVED: {
    label: "Not approved",
    tone: "rejected",
    nextTitle: "About this decision",
    nextText:
      "Unfortunately we can't open an account at this time. If you have questions, please contact NovaBank support and mention your application number.",
  },
};

// Title + text for each timeline step, by its state
export const STEP_INFO = {
  SUBMITTED: {
    title: "Application submitted",
    text: { DONE: "We received your application." },
  },
  UNDER_REVIEW: {
    title: "Under review",
    text: {
      CURRENT: "Our team is reviewing your details.",
      DONE: "Your details have been reviewed.",
    },
  },
  DECISION: {
    title: "Decision",
    text: {
      UPCOMING: "You will get an email with the decision.",
      DONE: "Your application was approved.",
      FAILED: "Your application was not approved.",
    },
  },
  ACCOUNT_OPENED: {
    title: "Account opened",
    text: {
      UPCOMING: "Your account will be opened after approval.",
      CURRENT: "We are opening your account.",
      DONE: "Your account is ready to use.",
    },
  },
};

// "2026-12-21T21:29:05.33" → "21 Dec 2026, 9:29 PM"
export function formatDateTime(value) {
  if (!value) return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleString("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
  });
}
