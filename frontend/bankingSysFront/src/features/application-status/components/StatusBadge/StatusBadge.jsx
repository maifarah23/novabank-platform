import { STAGE_INFO } from "../../constants/trackingStages";
import styles from "./StatusBadge.module.css";

// Backend stage (UNDER_REVIEW, APPROVED, ...) → coloured label
function StatusBadge({ stage }) {
  const info = STAGE_INFO[stage] ?? STAGE_INFO.UNDER_REVIEW;

  return (
    <span className={`${styles.badge} ${styles[info.tone]}`}>
      <span className={styles.dot} aria-hidden="true" />
      {info.label}
    </span>
  );
}

export default StatusBadge;
