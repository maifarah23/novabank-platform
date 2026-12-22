import { Check, Circle, Clock, X } from "lucide-react";

import { STEP_INFO, formatDateTime } from "../../constants/trackingStages";
import styles from "./TimelineStep.module.css";

// Backend state → icon + colour
const STATE_CONFIG = {
  DONE: { Icon: Check, className: styles.done, label: "Completed" },
  CURRENT: { Icon: Clock, className: styles.current, label: "In progress" },
  UPCOMING: { Icon: Circle, className: styles.upcoming, label: "Not started" },
  FAILED: { Icon: X, className: styles.failed, label: "Not approved" },
};

// One row of the timeline: { step: "UNDER_REVIEW", state: "CURRENT", date }
function TimelineStep({ step, isLast }) {
  const config = STATE_CONFIG[step.state] ?? STATE_CONFIG.UPCOMING;
  const info = STEP_INFO[step.step];
  const { Icon } = config;

  return (
    <li className={`${styles.step} ${step.state === "UPCOMING" ? styles.muted : ""}`}>
      <div className={styles.indicator}>
        <div className={`${styles.icon} ${config.className}`}>
          <Icon size={20} strokeWidth={2.5} aria-hidden="true" />
        </div>
        {!isLast && (
          <div
            className={`${styles.connector} ${step.state === "DONE" ? styles.connectorDone : ""}`}
          />
        )}
      </div>

      <div className={`${styles.content} ${isLast ? styles.contentLast : ""}`}>
        <div className={styles.titleRow}>
          <h3>{info?.title ?? step.step}</h3>
          {step.state === "CURRENT" && <span className={styles.currentTag}>In progress</span>}
        </div>
        <p>{info?.text?.[step.state] ?? ""}</p>
        {step.date && step.state !== "UPCOMING" && (
          <time className={styles.date} dateTime={step.date}>
            {formatDateTime(step.date)}
          </time>
        )}
        <span className={styles.srOnly}>{config.label}</span>
      </div>
    </li>
  );
}

export default TimelineStep;
