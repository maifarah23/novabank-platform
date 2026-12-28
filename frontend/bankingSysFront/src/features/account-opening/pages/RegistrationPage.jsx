import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";

import Sidebar from "../components/Sidebar/Sidebar";
import Stepper from "../components/Stepper/Stepper";
import styles from "./RegistrationPage.module.css";
import PersonalInfoForm from "../components/PersonalInfoForm/PersonalInfoForm";
import Button from "../components/Button/Button";
import { ArrowLeft, ArrowRight } from "lucide-react";
import ReviewConfirmation from "../components/ReviewConfirmation/ReviewConfirmation";
import EmailVerificationStep from "../components/EmailVerification/EmailVerificationStep";
import OtpInput from "../components/EmailVerification/OtpInput/OtpInput";
import DiditVerificationStep from "../components/DiditVerification/DiditVerificationStep";
import { DIDIT_STATUS } from "../constants/diditStatus";
import { TOTAL_STEPS } from "../constants/steps";
import Input from "../components/Input/Input";

import {
  createApplication,
  updatePersonalInfo,
  verifyEmailCode,
  resendEmailCode,
  getApplication,
  startIdentityVerification,
  getIdentityVerificationStatus,
  submitApplication,
  requestResumeCode,
  verifyResumeCode,
} from "../services/accountOpeningService";

// Fields the form shows (backend uses the same names)
const FORM_FIELDS = [
  "firstName",
  "lastName",
  "birthDate",
  "nationalId",
  "phone",
  "email",
];
// Backend name → form field (the @AssertTrue check "birth date matches ID")
const FIELD_ALIASES = { birthDateMatchingNationalId: "birthDate" };
// Business errors that belong to one field
const CODE_TO_FIELD = { 60001: "birthDate", 60002: "nationalId" };

// ApiError → { fieldName: message } for the form ({} = not a field error)
function toFormFieldErrors(error) {
  const result = {};

  if (Array.isArray(error.fieldErrors)) {
    for (const { field, message } of error.fieldErrors) {
      const name = FIELD_ALIASES[field] ?? field;
      if (FORM_FIELDS.includes(name) && !result[name]) result[name] = message;
    }
  }

  const codeField = CODE_TO_FIELD[error.code];
  if (codeField) result[codeField] = error.message;

  return result;
}

function RegistrationPage() {
  const navigate = useNavigate();
  const [currentStep, setCurrentStep] = useState(1);
  const [showResumeForm, setShowResumeForm] = useState(false);
  const [resumeNationalId, setResumeNationalId] = useState("");
  const [resumeCode, setResumeCode] = useState("");
  const [isResumeCodeRequested, setIsResumeCodeRequested] = useState(false);
  const [isVerifyingResumeCode, setIsVerifyingResumeCode] = useState(false);
  const [isRequestingResumeCode, setIsRequestingResumeCode] = useState(false);
  const [resumeRequestMessage, setResumeRequestMessage] = useState("");
  const [resumeRequestError, setResumeRequestError] = useState("");

  // Store registration data between steps
  const [formData, setFormData] = useState({
    personalInfo: {},
    employmentAddress: {},
  });

  const [isConfirmed, setIsConfirmed] = useState(false);

  const [otpCode, setOtpCode] = useState("");
  const isOtpComplete = /^\d{6}$/.test(otpCode);

  const [diditStatus, setDiditStatus] = useState(DIDIT_STATUS.IDLE);
  const [diditData, setDiditData] = useState(null);

  // ---------- Backend connection (steps 1 and 2) ----------
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState("");
  // Backend errors shown under the page-1 inputs: { fieldName: message }
  const [serverFieldErrors, setServerFieldErrors] = useState({});

  // { journeyKey, accessToken } from POST /applications. null = not created yet
  const [application, setApplication] = useState(null);
  // Last GET /{journeyKey} answer = the truth from the DB
  const [details, setDetails] = useState(null);
  const isEmailVerified = details?.emailVerification?.verified ?? false;

  // Step 2 timers as time points (ms): when the code expires, when Resend is allowed
  const [otpTimers, setOtpTimers] = useState(null);
  const [isResending, setIsResending] = useState(false);

  // STEP 3 "Didit states"
  const [isStartingDidit, setIsStartingDidit] = useState(false);
  const [diditErrorMessage, setDiditErrorMessage] = useState("");
  const [diditSessionId, setDiditSessionId] = useState(null);

  // Read the DB and put it on screen: page 1 data, page 2 email / timers / counters.
  // Never throws: if the read fails, the page keeps what it already shows.
  const syncFromBackend = async (app) => {
    try {
      const data = await getApplication(app.journeyKey, app.accessToken);
      const now = Date.now();

      setDetails(data);
      setFormData((prev) => ({
        ...prev,
        personalInfo: {
          firstName: data.firstName,
          lastName: data.lastName,
          birthDate: data.birthDate,
          nationality: data.nationality,
          nationalId: data.nationalId,
          phone: data.phone,
          email: data.email,
        },
      }));
      setOtpTimers({
        expiresAt: now + data.emailVerification.expiresInSeconds * 1000,
        resendAvailableAt:
          now + data.emailVerification.resendAvailableInSeconds * 1000,
      });
      return data;
    } catch (error) {
      console.error("Could not read the application:", error);
      return null;
    }
  };

  // ApiError → one readable message (adds field messages on 40001)
  const showError = (error) => {
    console.error(error);
    const fieldMessages = Array.isArray(error.fieldErrors)
      ? error.fieldErrors.map((f) => f.message)
      : [];
    setErrorMessage(
      [
        error.message || "Something went wrong. Please try again.",
        ...fieldMessages,
      ].join(" "),
    );
  };

  const handleRequestResumeCode = async (event) => {
    event.preventDefault();
    setIsRequestingResumeCode(true);
    setResumeRequestMessage("");
    setResumeRequestError("");

    try {
      const result = await requestResumeCode(resumeNationalId);
      setResumeRequestMessage(result.message);
      setIsResumeCodeRequested(true);
    } catch (error) {
      setResumeRequestError(
        error.message || "Could not request a verification code.",
      );
    } finally {
      setIsRequestingResumeCode(false);
    }
  };

  const handleVerifyResumeCode = async (event) => {
    event.preventDefault();
    setIsVerifyingResumeCode(true);
    setResumeRequestError("");
    setDiditErrorMessage("");

    try {
      const result = await verifyResumeCode(resumeNationalId, resumeCode);
      const app = {
        journeyKey: result.journeyKey,
        accessToken: result.accessToken,
      };

      setApplication(app);
      const data = await syncFromBackend(app);

      setCurrentStep(data?.currentStep ?? result.currentStep ?? 1);
      setOtpCode("");
      setIsConfirmed(false);
      setDiditSessionId(null);

      if (result.status === "Verified") {
        setDiditStatus(DIDIT_STATUS.VERIFIED);
      } else if (result.status === "VerificationFailed") {
        setDiditStatus(DIDIT_STATUS.FAILED);
      } else if (result.status === "VerificationPending") {
        try {
          const verification = await getIdentityVerificationStatus(
            app.journeyKey,
            app.accessToken,
          );

          if (verification.finished) {
            const approved = verification.providerStatus === "Approved";
            setDiditStatus(
              approved ? DIDIT_STATUS.VERIFIED : DIDIT_STATUS.FAILED,
            );
            if (approved) setCurrentStep(TOTAL_STEPS);
          } else if (verification.providerStatus === "In Review") {
            setDiditStatus(DIDIT_STATUS.MANUAL_REVIEW);
          } else if (verification.sessionId) {
            setDiditStatus(DIDIT_STATUS.VERIFYING);
            setDiditSessionId(verification.sessionId);
          } else {
            throw new Error("Didit did not return the existing session ID.");
          }
        } catch (error) {
          setDiditStatus(DIDIT_STATUS.FAILED);
          setDiditErrorMessage(
            error.message || "Could not check the existing Didit session.",
          );
        }
      } else {
        setDiditStatus(DIDIT_STATUS.IDLE);
      }

      setShowResumeForm(false);
      setIsResumeCodeRequested(false);
      setResumeCode("");
    } catch (error) {
      setResumeRequestError(error.message || "Could not verify the code.");
    } finally {
      setIsVerifyingResumeCode(false);
    }
  };
  // Step 1 "Next" (runs only after the form passes validation)
  const handlePersonalInfoSubmit = async (data) => {
    setIsSubmitting(true);
    setErrorMessage("");
    setServerFieldErrors({});

    try {
      if (!application) {
        // First time: create the draft → backend emails the code
        const result = await createApplication(data);
        const app = {
          journeyKey: result.journeyKey,
          accessToken: result.accessToken,
        };
        setApplication(app);
        setFormData((prev) => ({ ...prev, personalInfo: data })); // until the GET answers
        setOtpCode("");

        await syncFromBackend(app);
        setCurrentStep(2);
        return;
      }

      // Came back to page 1: save the edits
      const result = await updatePersonalInfo(
        application.journeyKey,
        application.accessToken,
        data,
      );
      setFormData((prev) => ({ ...prev, personalInfo: data })); // until the GET answers
      if (result.otpSent) setOtpCode(""); // new code emailed → old typing is useless

      await syncFromBackend(application);
      // Email already verified and unchanged → skip step 2
      setCurrentStep(result.emailVerificationRequired ? 2 : 3);
    } catch (error) {
      const fieldErrors = toFormFieldErrors(error);
      if (Object.keys(fieldErrors).length > 0) {
        // Show under the inputs + one short line in the red box
        setServerFieldErrors(fieldErrors);
        setErrorMessage("Please check the highlighted fields.");
      } else {
        showError(error); // e.g. 50301 email failed, server down
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  // Step 2 "Next" = verify the 6-digit code
  const handleVerifyEmail = async () => {
    if (isEmailVerified) {
      setCurrentStep(3); // already verified earlier
      return;
    }

    setIsSubmitting(true);
    setErrorMessage("");

    try {
      await verifyEmailCode(
        application.journeyKey,
        application.accessToken,
        otpCode,
      );
      await syncFromBackend(application); // verified: true
      setCurrentStep(3);
    } catch (error) {
      // 60017 wrong code, 60015 expired/locked → the backend message says which
      setOtpCode("");
      showError(error);
      await syncFromBackend(application); // attempts left / expiry from the DB
    } finally {
      setIsSubmitting(false);
    }
  };

  // Step 2 "Resend code"
  const handleResendCode = async () => {
    setIsResending(true);
    setErrorMessage("");

    try {
      await resendEmailCode(application.journeyKey, application.accessToken);
      setOtpCode("");
    } catch (error) {
      // 60013 too soon, 60018 limit reached, 50301 email failed
      showError(error);
    } finally {
      // Success or not: new timers + resends left from the DB
      await syncFromBackend(application);
      setIsResending(false);
    }
  };

  // Typing a new code hides the old error
  const handleOtpChange = (value) => {
    setOtpCode(value);
    if (errorMessage) setErrorMessage("");
  };

  // Step 3  Handel Didit
  const handleStartDidit = async () => {
    if (!application) {
      setDiditStatus(DIDIT_STATUS.FAILED);
      setDiditErrorMessage("Please complete the earlier steps first.");
      return;
    }

    // Open the tab during the click, before await, so the browser won't block it.
    const diditWindow = window.open("about:blank", "_blank");
    if (!diditWindow) {
      setDiditStatus(DIDIT_STATUS.FAILED);
      setDiditErrorMessage("Please allow pop-ups to continue with Didit.");
      return;
    }
    diditWindow.opener = null;
    setDiditSessionId(null);

    setIsStartingDidit(true);
    setDiditErrorMessage("");
    setDiditData(null);
    setDiditStatus(DIDIT_STATUS.VERIFYING);

    try {
      const session = await startIdentityVerification(
        application.journeyKey,
        application.accessToken,
      );

      if (!session.sessionId || !session.verificationUrl) {
        throw new Error("Didit did not return the session details.");
      }

      setDiditSessionId(session.sessionId);
      diditWindow.location.href = session.verificationUrl;
    } catch (error) {
      diditWindow.close();
      setDiditStatus(DIDIT_STATUS.FAILED);
      setDiditErrorMessage(
        error.message || "Could not start the Didit verification session.",
      );
    } finally {
      setIsStartingDidit(false);
    }
  };

  // **********  ********* ************ *********

  useEffect(() => {
    if (!diditSessionId || !application) return;

    let cancelled = false;
    let timeoutId;

    const checkStatus = async () => {
      try {
        const result = await getIdentityVerificationStatus(
          application.journeyKey,
          application.accessToken,
        );

        if (cancelled) return;

        if (result.finished) {
          const approved = result.providerStatus === "Approved";

          setDiditStatus(
            approved ? DIDIT_STATUS.VERIFIED : DIDIT_STATUS.FAILED,
          );
          setDiditErrorMessage(
            approved ? "" : `Didit result: ${result.providerStatus}`,
          );
          setDiditSessionId(null);
          return;
        }

        setDiditStatus(
          result.providerStatus === "In Review"
            ? DIDIT_STATUS.MANUAL_REVIEW
            : DIDIT_STATUS.VERIFYING,
        );

        timeoutId = window.setTimeout(checkStatus, 5000);
      } catch (error) {
        if (cancelled) return;

        setDiditStatus(DIDIT_STATUS.FAILED);
        setDiditErrorMessage(
          error.message || "Could not check the Didit verification status.",
        );
        setDiditSessionId(null);
      }
    };

    timeoutId = window.setTimeout(checkStatus, 5000);

    return () => {
      cancelled = true;
      window.clearTimeout(timeoutId);
    };
  }, [diditSessionId, application]);

  // ******** ******* ******* ***********

  // Step 4 "Submit" → backend gives the APP number → go to the status page.
  // Token goes in the navigation state (not the URL), so no email is needed there.
  // replace: true → the Back button cannot return to step 4
  const handleSubmitApplication = async () => {
    if (!application || !isConfirmed) return;

    setIsSubmitting(true);
    setErrorMessage("");
    try {
      const result = await submitApplication(
        application.journeyKey,
        application.accessToken,
        isConfirmed,
      );
      navigate(
        `/application-status?ref=${encodeURIComponent(result.applicationRef)}`,
        {
          replace: true,
          state: {
            journeyKey: application.journeyKey,
            accessToken: application.accessToken,
          },
        },
      );
    } catch (error) {
      showError(error); // 60007 / 60008 / network → shown above the buttons
    } finally {
      setIsSubmitting(false);
    }
  };

  // -----------------------------------------------------------------
  const handleNext = () => {
    if (currentStep === 3) {
      setIsConfirmed(false);
    }

    if (currentStep < TOTAL_STEPS) {
      setCurrentStep((prev) => prev + 1);
    }
  };

  const handlePrevious = () => {
    if (currentStep > 1) {
      setErrorMessage("");
      setCurrentStep((prev) => prev - 1);
    }
  };

  const canGoNext = {
    1: true,
    2: isEmailVerified || isOtpComplete,
    3: diditStatus === DIDIT_STATUS.VERIFIED,
    4: isConfirmed,
  }[currentStep];

  return (
    <div className={styles.registrationPage}>
      <Sidebar />

      <main
        className={`${styles.mainContent} ${
          showResumeForm ? styles.resumeMode : ""
        }`}
      >
        <header className={styles.header}>
          <h1>Open a NOVA BANK account</h1>
          <p>
            Already a customer?
            <a href="#"> Log in</a>
          </p>
          <button
            type="button"
            className={styles.linkButton}
            onClick={() => {
              setShowResumeForm(true);
              setErrorMessage("");
              setResumeRequestMessage("");
              setResumeRequestError("");
              setResumeCode("");
              setIsResumeCodeRequested(false);
            }}
          >
            Continue your application
          </button>
        </header>

        {!showResumeForm && <Stepper currentStep={currentStep} />}

        <div className={styles.stepContent}>
          {showResumeForm ? (
            <section className={styles.resumeCard}>
              <h2>Continue your application</h2>
              <p className={styles.resumeDescription}>
                Enter your National ID to request a verification code.
              </p>

              <form
                className={styles.resumeForm}
                onSubmit={
                  isResumeCodeRequested
                    ? handleVerifyResumeCode
                    : handleRequestResumeCode
                }
              >
                <Input
                  id="resume-national-id"
                  label="National ID"
                  value={resumeNationalId}
                  onChange={(event) => setResumeNationalId(event.target.value)}
                  inputMode="numeric"
                  autoComplete="off"
                  disabled={isResumeCodeRequested}
                  required
                />

                {isResumeCodeRequested && (
                  <OtpInput
                    length={6}
                    value={resumeCode}
                    onChange={setResumeCode}
                    centered
                  />
                )}

                {resumeRequestMessage && (
                  <p className={styles.resumeMessage} role="status">
                    {resumeRequestMessage}
                  </p>
                )}
                {resumeRequestError && (
                  <p className={styles.resumeError} role="alert">
                    {resumeRequestError}
                  </p>
                )}

                <Button
                  type="submit"
                  className={styles.resumeSubmit}
                  isLoading={
                    isRequestingResumeCode || isVerifyingResumeCode
                  }
                  disabled={
                    isResumeCodeRequested
                      ? !/^\d{6}$/.test(resumeCode)
                      : !resumeNationalId.trim()
                  }
                >
                  {isResumeCodeRequested
                    ? "Verify and continue"
                    : "Request verification code"}
                </Button>
              </form>

              <button
                type="button"
                className={`${styles.linkButton} ${styles.resumeBackButton}`}
                onClick={() => {
                  setShowResumeForm(false);
                  setIsResumeCodeRequested(false);
                  setResumeCode("");
                }}
              >
                Back to new application
              </button>
            </section>
          ) : currentStep === 1 ? (
            <>
              <h2>Personal Information</h2>
              <PersonalInfoForm
                onValidSubmit={handlePersonalInfoSubmit}
                initialValues={formData.personalInfo}
                serverErrors={serverFieldErrors}
              />
            </>
          ) : currentStep === 2 ? (
            <>
              <EmailVerificationStep
                code={otpCode}
                onCodeChange={handleOtpChange}
                maskedEmail={details?.maskedEmail}
                emailVerification={details?.emailVerification}
                otpTimers={otpTimers}
                onResend={handleResendCode}
                isResending={isResending}
                isVerified={isEmailVerified}
              />
            </>
          ) : currentStep === 3 ? (
            <>
              <DiditVerificationStep
                status={diditStatus}
                onStart={handleStartDidit}
                isStarting={isStartingDidit}
                errorMessage={diditErrorMessage}
              />
            </>
          ) : (
            <>
              <h2>Review & Confirmation</h2>
              <ReviewConfirmation
                personalInfo={formData.personalInfo}
                diditData={diditData}
                isIdentityVerified={diditStatus === DIDIT_STATUS.VERIFIED}
                isConfirmed={isConfirmed}
                onConfirmationChange={setIsConfirmed}
              />
            </>
          )}
        </div>

        {errorMessage && (
          <p className={styles.errorMessage} role="alert">
            {errorMessage}
          </p>
        )}

        {!showResumeForm && (
          <div className={styles.navigation}>
            {currentStep > 1 && (
              <Button
                type="button"
                onClick={handlePrevious}
                variant="secondary"
                icon={ArrowLeft}
                iconPosition="left"
                disabled={diditStatus === DIDIT_STATUS.VERIFIED}
              >
                Previous
              </Button>
            )}
            {currentStep === 1 ? (
              <Button
                type="submit"
                form="personal-info-form"
                variant="primary"
                icon={ArrowRight}
                iconPosition="right"
                disabled={isSubmitting}
              >
                {isSubmitting ? "Submitting..." : "Next"}
              </Button>
            ) : (
              <Button
                type="button"
                onClick={
                  currentStep === 2
                    ? handleVerifyEmail
                    : currentStep === TOTAL_STEPS
                      ? handleSubmitApplication
                      : handleNext
                }
                disabled={!canGoNext || isSubmitting}
                variant="primary"
                icon={ArrowRight}
                iconPosition="right"
              >
                {currentStep === 2 && isSubmitting
                  ? "Verifying..."
                  : currentStep === TOTAL_STEPS
                    ? isSubmitting
                      ? "Submitting..."
                      : "Submit"
                    : "Next"}
              </Button>
            )}
          </div>
        )}
      </main>
    </div>
  );
}

export default RegistrationPage;
