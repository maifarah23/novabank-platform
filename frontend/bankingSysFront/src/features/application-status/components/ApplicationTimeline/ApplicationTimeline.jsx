import TimelineStep from "../TimelineStep/TimelineStep";

import styles from "./ApplicationTimeline.module.css";

// timeline from the backend: [{ step, state, date }, ...] in order
function ApplicationTimeline({ timeline }) {
  return (
    <ol className={styles.timeline}>
      {timeline.map((step, index) => (
        <TimelineStep key={step.step} step={step} isLast={index === timeline.length - 1} />
      ))}
    </ol>
  );
}

export default ApplicationTimeline;
