import { Check } from "lucide-react";
import { STEPS } from "../../constants/steps";
import styles from "./Stepper.module.css";

function getStatuse(stepId, currentStep) {
  if (stepId < currentStep) return "done";
  if (stepId === currentStep) return "current";
  return "upcoming";
}

function Stepper({ currentStep, steps = STEPS }) {
  const current = steps.find((step) => step.id === currentStep);

  return (
    <nav aria-label="Account opening progress" className={styles.wrapper}>
      <ol className={styles.stepper}>
        {steps.map((step) => {
          const status = getStatuse(step.id, currentStep);
          return (
            <li
              key={step.id}
              className={`${styles.step} ${styles[status]}`}
              aria-current={status === "current" ? "step" : undefined}
            >
              <span className={styles.circle}>
                {status === "done" ? (
                  <Check className={styles.checkIcon} aria-hidden="true" />
                ) : (
                  step.id
                )}
              </span>
              <span className={styles.label}>{step.label}</span>
            </li>
          );
        })}
      </ol>

      {/* Shown only on small screens, where labels are hidden */}
      <p className={styles.mobileCaption}>
        Step {currentStep} of {steps.length}: <strong>{current?.label}</strong>
      </p>
    </nav>
  );
}

export default Stepper;
