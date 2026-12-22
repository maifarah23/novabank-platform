import { CircleAlert, CircleCheck, CircleX, Loader2 } from "lucide-react";
import styles from "./StatusBanner.module.css";

const ICONS = {
  loading: Loader2,
  success: CircleCheck,
  warning: CircleAlert,
  error: CircleX,
};

function StatusBanner({
  variant = "loading",
  title,
  className = "",
  children,
}) {
  const Icon = ICONS[variant];

  return (
    <div
      className={`${styles.banner} ${styles[variant]} ${className}`}
      role={variant === "error" ? "alert" : "status"}
    >
      <Icon className={styles.icon} aria-hidden="true" />
      <p className={styles.text}>
        {title && <strong>{title} </strong>}
        {children}
      </p>
    </div>
  );
}
export default StatusBanner;
