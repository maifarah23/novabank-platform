import { Loader2 } from "lucide-react";
import styles from "./Button.module.css";

function Button({
  children,
  variant = "primary",
  type = "button",
  icon: Icon,
  iconPosition = "right",
  isLoading = false,
  disabled = false,
  className = "",
  ...props
}) {
  const showLeftIcon = !isLoading && Icon && iconPosition === "left";
  const showRightIcon = !isLoading && Icon && iconPosition === "right";
  return (
    <button
      type={type}
      className={`${styles.button} ${styles[variant]} ${className}`}
      disabled={disabled || isLoading}
      aria-busy={isLoading}
      {...props}
    >
      {isLoading && <Loader2 className={styles.spinner} aria-hidden="true" />}
      {showLeftIcon && <Icon className={styles.icon} aria-hidden="true" />}

      <span>{children}</span>

      {showRightIcon && <Icon className={styles.icon} aria-hidden="true" />}
    </button>
  );
}

export default Button;
