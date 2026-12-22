import { useEffect, useState } from "react";
import { Check, Copy } from "lucide-react";

import StatusBadge from "../StatusBadge/StatusBadge";
import { formatDateTime } from "../../constants/trackingStages";
import styles from "./ApplicationHeader.module.css";

function ApplicationHeader({ firstName, applicationRef, stage, submittedDate, lastUpdated }) {
  const [copied, setCopied] = useState(false);

  // "Copied" goes back to the copy icon after 2 seconds
  useEffect(() => {
    if (!copied) return undefined;
    const timer = setTimeout(() => setCopied(false), 2000);
    return () => clearTimeout(timer);
  }, [copied]);

  const copyReference = async () => {
    try {
      await navigator.clipboard.writeText(applicationRef);
      setCopied(true);
    } catch {
      // Clipboard blocked by the browser: the number is still visible to copy by hand
    }
  };

  return (
    <section className={styles.header}>
      <div className={styles.top}>
        <div>
          <h1 className={styles.title}>Hello, {firstName}</h1>
          <p className={styles.subtitle}>Here is the latest update on your application.</p>
        </div>
        <StatusBadge stage={stage} />
      </div>

      <dl className={styles.facts}>
        <div className={styles.fact}>
          <dt>Application number</dt>
          <dd className={styles.reference}>
            <span>{applicationRef}</span>
            <button
              type="button"
              className={styles.copyButton}
              onClick={copyReference}
              aria-label={copied ? "Application number copied" : "Copy application number"}
            >
              {copied ? <Check size={16} /> : <Copy size={16} />}
              <span>{copied ? "Copied" : "Copy"}</span>
            </button>
          </dd>
        </div>

        <div className={styles.fact}>
          <dt>Submitted</dt>
          <dd>{formatDateTime(submittedDate)}</dd>
        </div>

        <div className={styles.fact}>
          <dt>Last update</dt>
          <dd>{formatDateTime(lastUpdated)}</dd>
        </div>
      </dl>
    </section>
  );
}

export default ApplicationHeader;
