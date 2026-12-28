import styles from "./OtpInput.module.css";
import { useRef } from "react";
function OtpInput({ length = 6, value, onChange, centered = false }) {
  const inputRefs = useRef([]);
  const handleChange = (event, index) => {
    const digit = event.target.value.slice(-1);
    if (digit && !/^\d$/.test(digit)) return;

    const digits = value.padEnd(length, " ").split("");
    digits[index] = digit || " ";
    onChange(digits.join("").trimEnd());
    if (digit && index < length - 1) {
      inputRefs.current[index + 1]?.focus();
    }
  };
  const handleKeyDown = (event, index) => {
    if (event.key !== "Backspace" || value[index] || index === 0) return;

    event.preventDefault();

    const previousIndex = index - 1;
    const digits = value.padEnd(length, " ").split("");
    digits[previousIndex] = " ";

    onChange(digits.join("").trimEnd());
    inputRefs.current[previousIndex]?.focus();
  };
  return (
    <fieldset
      className={`${styles.fieldset} ${centered ? styles.centered : ""}`}
    >
      <legend className={styles.legend}>Verification code</legend>

      <div className={styles.inputs}>
        {Array.from({ length }, (_, index) => (
          <input
            key={index}
            className={styles.input}
            type="text"
            inputMode="numeric"
            pattern="[0-9]*"
            autoComplete={index === 0 ? "one-time-code" : "off"}
            aria-label={`Digit ${index + 1} of ${length}`}
            value={value[index]?.trim() ?? ""}
            onChange={(event) => handleChange(event, index)}
            onKeyDown={(event) => handleKeyDown(event, index)}
            ref={(element) => {
              inputRefs.current[index] = element;
            }}
            autoFocus={index === 0}
          />
        ))}
      </div>
    </fieldset>
  );
}

export default OtpInput;
