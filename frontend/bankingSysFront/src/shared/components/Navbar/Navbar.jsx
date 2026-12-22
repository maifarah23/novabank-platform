
import { NavLink } from "react-router-dom";
import Logo from "../Logo/Logo";

import styles from "./Navbar.module.css";

function Navbar() {
  return (
    <nav className={styles.navbar}>

      <Logo />

      <div className={styles.navLinks}>
        <NavLink
          to="/application-status"
          className={({ isActive }) =>
            isActive ? styles.activeLink : styles.link
          }
        >
          Application
        </NavLink>

        <NavLink
          to="/my-card"
          className={({ isActive }) =>
            isActive ? styles.activeLink : styles.link
          }
        >
          My Card
        </NavLink>

      </div>

    </nav>
  );
}

export default Navbar;
