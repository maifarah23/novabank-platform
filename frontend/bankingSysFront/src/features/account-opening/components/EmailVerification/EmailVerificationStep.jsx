import { useEffect, useState } from "react";
import { Check, Mail } from "lucide-react";
// import Input from "../Input/Input";
import styles from "./EmailVerificationStep.module.css";
import OtpInput from "./OtpInput/OtpInput";

const OTP_LENGHT = 6;

// 125 → "2:05"
function formatTime(totalSeconds) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = String(totalSeconds % 60).padStart(2, "0");
  return `${minutes}:${seconds}`;
}

// Seconds left until a time point (ms). Re-renders every second.
function useSecondsLeft(targetTime) {
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (!targetTime) return undefined;
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [targetTime]);

  if (!targetTime) return 0;
  return Math.max(0, Math.ceil((targetTime - now) / 1000));
}

function EmailVerificationStep({
  code,
  onCodeChange,
  maskedEmail, // "m***@gmail.com" from GET /{journeyKey}
  emailVerification, // { verified, remainingResends, remainingAttempts, ... }
  otpTimers, // { expiresAt, resendAvailableAt } in ms
  onResend,
  isResending = false,
  isVerified = false,
}) {
  const expiresIn = useSecondsLeft(otpTimers?.expiresAt);
  const resendIn = useSecondsLeft(otpTimers?.resendAvailableAt);

  const isLoaded = Boolean(emailVerification);
  const remainingResends = emailVerification?.remainingResends ?? 0;
  const remainingAttempts = emailVerification?.remainingAttempts ?? 0;

  // The current code can still be used: time left AND tries left
  const isCodeUsable = expiresIn > 0 && remainingAttempts > 0;

  const canResend =
    isLoaded && resendIn === 0 && remainingResends > 0 && !isResending;

  // Resend button text
  let resendLabel = "Resend code";
  if (isResending) resendLabel = "Sending...";
  else if (isLoaded && remainingResends === 0)
    resendLabel = "No more codes can be sent";
  else if (resendIn > 0) resendLabel = `Resend code in ${formatTime(resendIn)}`;

  // Already verified (e.g. came back with "Previous")
  if (isVerified) {
    return (
      <section className={styles.card}>
        <div className={styles.iconWrapper} aria-hidden="true">
          <Mail className={styles.mailIcon} />
          <span className={styles.badge}>
            <Check className={styles.badgeIcon} />
          </span>
        </div>
        <h2 className={styles.title}>Email verified</h2>
        <p className={styles.description}>
          <strong>{maskedEmail}</strong> is verified. Press Next to continue.
        </p>
      </section>
    );
  }
  return (
    <>
      <section className={styles.card}>
        <div className={styles.iconWrapper} aria-hidden="true">
          <Mail className={styles.mailIcon} />
          <span className={styles.badge}>
            <Check className={styles.badgeIcon} />
          </span>
        </div>

        <h2 className={styles.title}>Check your email</h2>

        <p className={styles.description}>
          We've sent a {OTP_LENGHT}-digit code to{" "}
          <strong>{maskedEmail || "your email"}</strong>
          <br />
          {!isLoaded ? null : isCodeUsable ? (
            <>
              It expires in <strong>{formatTime(expiresIn)}</strong>.
            </>
          ) : expiresIn === 0 ? (
            <span className={styles.warning}>
              This code has expired. Please request a new one.
            </span>
          ) : (
            <span className={styles.warning}>
              Too many wrong tries. Please request a new code.
            </span>
          )}
        </p>

        <OtpInput length={OTP_LENGHT} value={code} onChange={onCodeChange} />

        {/* Attempts left for the current code (from the DB) */}
        <div className={styles.feedback} aria-live="polite">
          {isLoaded && isCodeUsable && (
            <span className={styles.hint}>
              {remainingAttempts} attempt{remainingAttempts === 1 ? "" : "s"}{" "}
              left
            </span>
          )}
        </div>

        <button
          type="button"
          className={styles.resendButton}
          onClick={onResend}
          disabled={!canResend}
        >
          {resendLabel}
        </button>
        {isLoaded && remainingResends > 0 && (
          <p className={styles.hint}>
            {remainingResends} new code{remainingResends === 1 ? "" : "s"} left
          </p>
        )}
      </section>
    </>
  );
}
export default EmailVerificationStep;
