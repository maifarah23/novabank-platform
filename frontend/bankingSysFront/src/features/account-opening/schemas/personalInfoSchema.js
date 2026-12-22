import { z } from "zod";

const personalInfoSchema = z
  .object({
    firstName: z.string().trim().min(2, "Firist Name is required"),

    lastName: z.string().trim().min(2, "Last Name is required"),

    birthDate: z.iso
      .date("Invalid Date of birth")
      .refine(
        (value) => value <= new Date().toISOString().slice(0, 10),
        "Date of birth cannot be in the future",
      ),

    nationality: z.literal("EG", {
      error: "Only Egyptian nationality is supported",
    }),

    nationalId: z
      .string()
      .regex(/^\d{14}$/, "National ID must contain exactly 14 digits"),

    phone: z
      .string()
      .regex(/^01[0125]\d{8}$/, "Enter a valid Egyptian mobile number"),

    // password: z
    //   .string()
    //   .trim()
    //   .min(1, "Password is required")
    //   .min(8, "Password must be at least 8 characters")
    //   .regex(/[A-Z]/, "Must contain at least one uppercase letter")
    //   .regex(/[a-z]/, "Must contain at least one lowercase letter")
    //   .regex(/[0-9]/, "Must contain at least one number")
    //   .regex(/[^A-Za-z0-9]/, "Must contain at least one special character"),

    // confirmPassword: z.string().min(1, "Please confirm your password"),

    email: z
      .string()
      .trim()
      .min(1, "Email is required")
      .email("Please enter a valid email address"),
  })
  .refine((data) => data.password === data.confirmPassword, {
    message: "Password not match",
    path: ["confirmPassword"],
  });
export default personalInfoSchema;
