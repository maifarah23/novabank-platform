import { useEffect } from "react";
import personalInfoSchema from "../../schemas/personalInfoSchema";
import styles from "./PersonalInfoForm.module.css";
import Input from "../../components/Input/Input";
import Select from "../../components/Select/Select";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";

const NO_ERRORS = {};

// serverErrors: { fieldName: message } from the backend (40001 / 60001 / 60002)
function PersonalInfoForm({
  onValidSubmit,
  initialValues = {},
  serverErrors = NO_ERRORS,
}) {
  const {
    register,
    handleSubmit,
    setError,
    setFocus,
    formState: { errors },
  } = useForm({
    resolver: zodResolver(personalInfoSchema),
    defaultValues: {
      firstName: initialValues.firstName || "",
      lastName: initialValues.lastName || "",
      birthDate: initialValues.birthDate || "",
      nationality: initialValues.nationality || "EG",
      nationalId: initialValues.nationalId || "",
      phone: initialValues.phone || "",
      email: initialValues.email || "",
    },
  });

  // Backend errors → shown under the matching input, focus the first one
  useEffect(() => {
    const fieldNames = Object.keys(serverErrors);
    fieldNames.forEach((name) =>
      setError(name, { type: "server", message: serverErrors[name] }),
    );
    if (fieldNames.length > 0) setFocus(fieldNames[0]);
  }, [serverErrors, setError, setFocus]);

  const onSubmit = async (data) => {
    await onValidSubmit(data);
  };
  return (
    <>
      <form
        id="personal-info-form"
        className={styles.form}
        onSubmit={handleSubmit(onSubmit)}
      >
        <div className={styles.row}>
          <Input
            id="firstName"
            label="First Name"
            placeholder="Mai"
            hint="Enter Your First Name here..."
            {...register("firstName")}
            error={errors.firstName?.message}
          ></Input>
          <Input
            id="lastName"
            label="Last Name"
            placeholder="Farah"
            hint="Enter Your Last Name here..."
            {...register("lastName")}
            error={errors.lastName?.message}
          ></Input>
          <Input
            id="birthDate"
            label="Date of Birth"
            type="date"
            {...register("birthDate")}
            error={errors.birthDate?.message}
          />
          <Select
            id="nationality"
            label="Nationality"
            placeholder="Egyptian"
            options={[{ value: "EG", label: "Egyptian" }]}
            disabled={true}
            {...register("nationality")}
            error={errors.nationality?.message}
          ></Select>
          <Input
            id="nationalId"
            label="National ID"
            placeholder="Enter your 14-digit national ID"
            maxLength={14}
            {...register("nationalId")}
            error={errors.nationalId?.message}
          ></Input>
          <Input
            id="phone"
            label="Phone Number"
            placeholder="Enter your phone number"
            type="tel"
            maxLength={11}
            {...register("phone")}
            error={errors.phone?.message}
          ></Input>
          <div className={styles.fullWidth}>
            <Input
              id="email"
              label="Email Address"
              placeholder="Enter your email"
              type="email"
              {...register("email")}
              error={errors.email?.message}
            ></Input>
          </div>{" "}
        </div>
      </form>
    </>
  );
}
export default PersonalInfoForm;
