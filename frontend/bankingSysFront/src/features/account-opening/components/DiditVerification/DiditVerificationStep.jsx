import { ArrowRight, Check, RotateCcw, ShieldCheck } from "lucide-react";
import Button from "../Button/Button";
import StatusBanner from "../StatusBanner/StatusBanner";
import { DIDIT_STATUS } from "../../constants/diditStatus";
import styles from "./DiditVerificationStep.module.css";

const CHECKLIST = [
  "Upload your National ID (front & back)",
  "Take a selfie",
  "We'll match your documents and verify your identity",
];

// Banner shown for each status (idle has no banner)
const BANNERS = {
  [DIDIT_STATUS.VERIFYING]: {
    variant: "loading",
    title: "Verifying your identity…",
    text: "This usually takes less than a minute.",
  },
  [DIDIT_STATUS.VERIFIED]: {
    variant: "success",
    title: "Your identity has been verified.",
  },
  [DIDIT_STATUS.MANUAL_REVIEW]: {
    variant: "warning",
    title: "Your information needs a manual review.",
    text: "We'll email you once it's completed.",
  },
  [DIDIT_STATUS.FAILED]: {
    variant: "error",
    title: "We couldn't verify your identity.",
    text: "Please try again with a clear photo of your ID.",
  },
};

function DiditVerificationStep({
  status = DIDIT_STATUS.IDLE,
  isStarting = false,
  errorMessage,
  onStart,
}) {
  const banner = BANNERS[status];
  const isVerified = status === DIDIT_STATUS.VERIFIED;
  const isFailed = status === DIDIT_STATUS.FAILED;
  const isBlocked =
    status === DIDIT_STATUS.VERIFYING || status === DIDIT_STATUS.MANUAL_REVIEW;

  return (
    <section className={styles.card} aria-labelledby="didit-title">
      {status === DIDIT_STATUS.IDLE && (
        <div className={styles.iconFrame} aria-hidden="true">
          <ShieldCheck className={styles.shieldIcon} />
        </div>
      )}

      <h2 id="didit-title" className={styles.title}>
        Identity Verification
      </h2>
      <p className={styles.subtitle}>
        Please complete the verification process with Didit
      </p>

      <ul className={styles.checklist}>
        {CHECKLIST.map((item) => (
          <li key={item} className={styles.checkItem}>
            <span className={styles.checkDot} aria-hidden="true">
              <Check />
            </span>
            {item}
          </li>
        ))}
      </ul>

      {banner && (
        <StatusBanner
          variant={banner.variant}
          title={banner.title}
          className={styles.banner}
        >
          {errorMessage || banner.text}
        </StatusBanner>
      )}

      {!isVerified && (
        <div className={styles.action}>
          <Button
            onClick={onStart}
            isLoading={isStarting}
            disabled={isBlocked}
            icon={isFailed ? RotateCcw : ArrowRight}
          >
            {isFailed ? "Try again" : "Start Didit Session"}
          </Button>
        </div>
      )}
    </section>
  );
}

export default DiditVerificationStep;
