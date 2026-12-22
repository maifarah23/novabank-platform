import {
  CalendarDays,
  Flag,
  IdCard,
  Info,
  Mail,
  MapPin,
  Phone,
  ShieldCheck,
  User,
} from "lucide-react";
import StatusBanner from "../StatusBanner/StatusBanner";
import styles from "./ReviewConfirmation.module.css";

const NATIONALITY_LABELS = { EG: "Egyptian" };

// "2001-07-07" -> "07/07/2001" (no Date object, so no timezone surprises)
function formatDate(isoDate) {
  if (!isoDate) return "";
  const [year, month, day] = isoDate.split("-");
  return `${day}/${month}/${year}`;
}

// "29001011234567" -> "••••••••••4567"
function maskNationalId(id) {
  return id ? id.replace(/\d(?=\d{4})/g, "•") : "";
}

function nationalityLabel(code) {
  return NATIONALITY_LABELS[code] ?? code;
}

// One grid of "icon + label + value" items, used by both sections
function InfoGrid({ items }) {
  return (
    <div className={styles.grid}>
      {items.map(({ key, icon: Icon, label, value, note }) => (
        <div key={key} className={styles.item}>
          <Icon className={styles.icon} aria-hidden="true" />

          <div className={styles.text}>
            <span className={styles.label}>
              {label}
              {note && <Info className={styles.noteIcon} aria-hidden="true" />}
            </span>
            <strong className={styles.value}>{value || "—"}</strong>
            {note && (
              <span className={styles.note}>
                On your ID: <bdi>{note}</bdi>
              </span>
            )}
          </div>
        </div>
      ))}
    </div>
  );
}

function ReviewConfirmation({
  personalInfo = {},
  diditData = null, // { fullName, birthDate, nationality, address } from Didit
  isIdentityVerified = false,
  isConfirmed,
  onConfirmationChange,
}) {
  const fullName = [personalInfo.firstName, personalInfo.lastName]
    .filter(Boolean)
    .join(" ");

  // Section 1 – what the user typed in step 1
  const personalItems = [
    {
      key: "name",
      icon: User,
      label: "Full Name",
      value: fullName,
      note: diditData?.fullName, // name read from the ID, if Didit sent it
    },
    {
      key: "email",
      icon: Mail,
      label: "Email Address",
      value: personalInfo.email,
    },
    {
      key: "phone",
      icon: Phone,
      label: "Phone Number",
      value: personalInfo.phone,
    },
    {
      key: "birthDate",
      icon: CalendarDays,
      label: "Date of Birth",
      value: formatDate(personalInfo.birthDate),
    },
    {
      key: "nationality",
      icon: Flag,
      label: "Nationality",
      value: nationalityLabel(personalInfo.nationality),
    },
    {
      key: "nationalId",
      icon: IdCard,
      label: "National ID",
      value: maskNationalId(personalInfo.nationalId),
    },
  ];

  // Section 2 – what Didit read from the documents
  const diditItems = diditData
    ? [
        {
          key: "diditName",
          icon: User,
          label: "Name on ID",
          value: diditData.fullName,
        },
        {
          key: "diditBirthDate",
          icon: CalendarDays,
          label: "Date of Birth",
          value: formatDate(diditData.birthDate),
        },
        {
          key: "diditNationality",
          icon: Flag,
          label: "Nationality",
          value: nationalityLabel(diditData.nationality),
        },
        {
          key: "diditAddress",
          icon: MapPin,
          label: "Address",
          value: diditData.address,
        },
      ]
    : [];

  return (
    <section className={styles.card} aria-labelledby="review-title">
      <h2 id="review-title" className={styles.title}>
        Your Information
      </h2>

      <InfoGrid items={personalItems} />

      {/* Didit data – kept in its own place */}
      {/* <div className={styles.diditSection}>
        <h3 className={styles.sectionTitle}>
          <ShieldCheck className={styles.sectionIcon} aria-hidden="true" />
          Verified by Didit
        </h3>

        {diditData ? (
          <InfoGrid items={diditItems} />
        ) : (
          <p className={styles.placeholder}>
            Identity verification information will appear here after completing
            Didit.
          </p>
        )}
      </div> */}

      {/* -------------------------------------------------------------------- */}

      {isIdentityVerified && (
        <StatusBanner variant="success">
          Your identity has been verified successfully through Didit.
        </StatusBanner>
      )}

      <label className={styles.consent}>
        <input
          type="checkbox"
          checked={isConfirmed}
          onChange={(event) => onConfirmationChange(event.target.checked)}
        />
        <span>
          I have read and agree to the{" "}
          <a href="/privacy" target="_blank" rel="noreferrer">
            Privacy Notice
          </a>
        </span>
      </label>
    </section>
  );
}

export default ReviewConfirmation;
