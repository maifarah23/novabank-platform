import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useSearchParams } from "react-router-dom";
import { Info, RefreshCw, Search } from "lucide-react";

import Logo from "../../../shared/components/Logo/Logo";
import Button from "../../account-opening/components/Button/Button";
import ApplicationHeader from "../components/ApplicationHeader/ApplicationHeader";
import ApplicationTimeline from "../components/ApplicationTimeline/ApplicationTimeline";
import TrackApplicationForm from "../components/TrackApplicationForm/TrackApplicationForm";
import { STAGE_INFO } from "../constants/trackingStages";
import { getApplicationTracking, trackApplication } from "../services/trackingService";

import styles from "./ApplicationStatus.module.css";

// Two ways in:
//  A) Right after Submit: RegistrationPage passes { journeyKey, accessToken } in the
//     navigation state → GET /tracking, no email needed. Survives a refresh in the same tab.
//  B) Email link / landing page button: no state → form (number from ?ref= + email) → POST /track
function ApplicationStatus() {
  const location = useLocation();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();

  const journeyKey = location.state?.journeyKey ?? null;
  const accessToken = location.state?.accessToken ?? null;
  const hasSession = Boolean(journeyKey && accessToken);
  const refFromUrl = searchParams.get("ref") ?? "";

  const [tracking, setTracking] = useState(null);
  const [isLoading, setIsLoading] = useState(hasSession);
  const [notice, setNotice] = useState("");
  // Number + email of the last successful lookup (way B), used by "Refresh"
  const [lookup, setLookup] = useState(null);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [refreshError, setRefreshError] = useState("");

  // Way A: load with the registration token
  useEffect(() => {
    if (!journeyKey || !accessToken) return undefined;

    let ignore = false;
    getApplicationTracking(journeyKey, accessToken)
      .then((data) => {
        if (!ignore) setTracking(data);
      })
      .catch(() => {
        // Token no longer valid → fall back to the form (way B)
        if (!ignore) {
          setNotice(
            "We couldn't load your application automatically. Please enter your application number and email.",
          );
        }
      })
      .finally(() => {
        if (!ignore) setIsLoading(false);
      });

    return () => {
      ignore = true;
    };
  }, [journeyKey, accessToken]);

  // Way B: form submit. Errors are thrown back to the form, which shows them
  const handleTrack = async (applicationRef, email) => {
    const data = await trackApplication(applicationRef, email);
    setTracking(data);
    setLookup({ applicationRef, email });
    setNotice("");
    setSearchParams({ ref: data.applicationRef }, { replace: true });
  };

  const handleRefresh = async () => {
    setIsRefreshing(true);
    setRefreshError("");
    try {
      const data = hasSession
        ? await getApplicationTracking(journeyKey, accessToken)
        : await trackApplication(lookup.applicationRef, lookup.email);
      setTracking(data);
    } catch (error) {
      setRefreshError(error.message || "Could not refresh. Please try again.");
    } finally {
      setIsRefreshing(false);
    }
  };

  // Back to an empty form (also drops the registration token from the navigation state)
  const handleTrackAnother = () => {
    setTracking(null);
    setLookup(null);
    setNotice("");
    setRefreshError("");
    navigate("/application-status", { replace: true });
  };

  const stageInfo = tracking ? (STAGE_INFO[tracking.stage] ?? STAGE_INFO.UNDER_REVIEW) : null;

  return (
    <div className={styles.page}>
      <header className={styles.topBar}>
        <div className={styles.topBarInner}>
          <Link to="/" className={styles.brandLink} aria-label="NovaBank home">
            <Logo />
          </Link>
          <Link to="/" className={styles.topLink}>
            Open an account
          </Link>
        </div>
      </header>

      <main className={styles.container}>
        {isLoading ? (
          <section className={styles.loadingCard} aria-busy="true">
            <div className={styles.skeletonTitle} />
            <div className={styles.skeletonLine} />
            <div className={styles.skeletonLine} />
            <p className={styles.loadingText}>Loading your application...</p>
          </section>
        ) : tracking ? (
          <div className={styles.result}>
            <ApplicationHeader
              firstName={tracking.firstName}
              applicationRef={tracking.applicationRef}
              stage={tracking.stage}
              submittedDate={tracking.submittedDate}
              lastUpdated={tracking.lastUpdated}
            />

            <section className={`${styles.nextSteps} ${styles[stageInfo.tone]}`}>
              <Info className={styles.nextIcon} aria-hidden="true" />
              <div>
                <h2>{stageInfo.nextTitle}</h2>
                <p>{stageInfo.nextText}</p>
              </div>
            </section>

            <section className={styles.card} aria-labelledby="progress-title">
              <h2 id="progress-title" className={styles.cardTitle}>
                Application progress
              </h2>
              <ApplicationTimeline timeline={tracking.timeline} />
            </section>

            {refreshError && (
              <p className={styles.refreshError} role="alert">
                {refreshError}
              </p>
            )}

            <div className={styles.actions}>
              <Button
                variant="secondary"
                icon={RefreshCw}
                iconPosition="left"
                onClick={handleRefresh}
                isLoading={isRefreshing}
              >
                Refresh status
              </Button>
              <Button
                variant="secondary"
                icon={Search}
                iconPosition="left"
                onClick={handleTrackAnother}
              >
                Track another application
              </Button>
            </div>
          </div>
        ) : (
          <TrackApplicationForm
            key={refFromUrl}
            defaultRef={refFromUrl}
            notice={notice}
            onTrack={handleTrack}
          />
        )}
      </main>
    </div>
  );
}

export default ApplicationStatus;
