import styles from "./ContentHeader.module.css";
function ContentHeader({ text, subText, paragraph, variant = "sidebar" }) {
  return (
    <>
      <div className={`${styles.content} ${styles[variant]}`}>
        <h1>
          {text}
          <span>{subText} </span>
        </h1>
        <p>{paragraph}</p>
      </div>
    </>
  );
}
export default ContentHeader;
