import ContentHeader from "../../../../shared/components/ContentHeader/ContentHeader";
import Logo from "../../../../shared/components/Logo/Logo";
import styles from "./Sidebar.module.css";

function Sidebar() {
  return (
    <aside className={styles.sidebar}>
      <Logo />
      <ContentHeader
        text="Secure digital banking,"
        subText="built around you."
        paragraph="Manage accounts, cards, transfers and payments from one trusted place."
      />
      <div className={styles.footer}>
        <span>◆</span>
        <p>Protected with 256-bit encryption</p>
      </div>
    </aside>
  );
}

export default Sidebar;
