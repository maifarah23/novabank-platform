import styles from "./Select.module.css";
function Select({
  id,
  label,
  options = [],
  placeholder = "Select an option",
  error,
  disabled = false,
  ...props
}) {
  return (
    <div className={styles.field}>
      <label htmlFor={id} className={styles.label}>
        {label}
      </label>

      <select
        id={id}
        className={`${styles.select} ${error ? styles.inputError : ""}`}
        disabled={disabled}
        defaultValue=""
        aria-invalid={Boolean(error)}
        {...props}
      >
        <option value="" disabled>
          {placeholder}
        </option>

        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>

      {error && <small className={styles.error}>{error}</small>}
    </div>
  );
}
export default Select;
