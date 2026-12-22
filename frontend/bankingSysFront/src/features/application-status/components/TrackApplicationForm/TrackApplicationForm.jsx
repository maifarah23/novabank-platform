import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Search } from "lucide-react";

import Input from "../../../account-opening/components/Input/Input";
import Button from "../../../account-opening/components/Button/Button";
import StatusBanner from "../../../account-opening/components/StatusBanner/StatusBanner";
import styles from "./TrackApplicationForm.module.css";

// Same rules as the backend TrackApplicationRequest
const trackSchema = z.object({
  applicationRef: z
    .string()
    .trim()
    .min(1, "Application number is required")
    .regex(/^APP-\d{6,10}$/i, "Enter a valid application number, for example APP-100002"),
  email: z
    .string()
    .trim()
    .min(1, "Email is required")
    .email("Enter a valid email address"),
});

// Application number (filled from ?ref= in the email link) + email → onTrack
function TrackApplicationForm({ defaultRef = "", notice = "", onTrack }) {
  const [serverError, setServerError] = useState("");

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(trackSchema),
    defaultValues: { applicationRef: defaultRef, email: "" },
  });

  const submit = async (values) => {
    setServerError("");
    try {
      await onTrack(values.applicationRef, values.email);
    } catch (error) {
      // 404 60025 / 429 60026 / network → backend message as it is
      setServerError(error.message || "Something went wrong. Please try again.");
    }
  };

  return (
    <section className={styles.card} aria-labelledby="track-title">
      <h1 id="track-title" className={styles.title}>
        Track your application
      </h1>
      <p className={styles.subtitle}>
        Enter the application number from your confirmation email and the
        email address you applied with.
      </p>

      {notice && (
        <StatusBanner variant="warning" className={styles.banner}>
          {notice}
        </StatusBanner>
      )}

      <form className={styles.form} onSubmit={handleSubmit(submit)} noValidate>
        <Input
          id="applicationRef"
          label="Application number"
          placeholder="APP-100002"
          autoComplete="off"
          error={errors.applicationRef?.message}
          {...register("applicationRef")}
        />

        <Input
          id="trackEmail"
          label="Email address"
          type="email"
          placeholder="you@example.com"
          autoComplete="email"
          error={errors.email?.message}
          {...register("email")}
        />

        {serverError && (
          <StatusBanner variant="error" className={styles.banner}>
            {serverError}
          </StatusBanner>
        )}

        <Button
          type="submit"
          variant="primary"
          icon={Search}
          iconPosition="left"
          isLoading={isSubmitting}
          className={styles.submit}
        >
          {isSubmitting ? "Checking..." : "Track application"}
        </Button>
      </form>
    </section>
  );
}

export default TrackApplicationForm;
