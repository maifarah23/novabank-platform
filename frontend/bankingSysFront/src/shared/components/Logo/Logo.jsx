import styles from "./Logo.module.css";
function Logo() {
  return (
    <>
      <div className={styles.logo}>
        <div className={styles.logoIcon}>N</div>

        <h2>
          NOVA<span>BANK</span>
        </h2>
      </div>
    </>
  );
}

export default Logo;
