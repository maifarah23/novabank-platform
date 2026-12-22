import axios from "axios";

// Error with the backend details (ApiError: status, code, message, fieldErrors)
export class ApiError extends Error {
  constructor(message, status, code = null, fieldErrors = null) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;

    this.fieldErrors = fieldErrors;
  }
}

export const apiClient = axios.create({
  baseURL: "/api/v1",
  headers: {
    Accept: "application/json",
  },
  timeout: 20000,
});

// Turn every axios error into one simple ApiError
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    // The server answered with an error status (4xx / 5xx)
    if (error.response) {
      const { status, data } = error.response;

      // 502/503/504 with no JSON = Vite proxy could not reach the backend
      const fallback =
        status >= 502
          ? "Cannot reach the server. Please try again."
          : "Something went wrong. Please try again.";

      return Promise.reject(
        new ApiError(
          data?.message || fallback,
          status,
          data?.code ?? null,
          data?.fieldErrors ?? null,
        ),
      );
    }

    // No answer at all: timeout or network problem
    const message =
      error.code === "ECONNABORTED"
        ? "The server is taking too long. Please try again."
        : "Cannot reach the server. Please try again.";

    return Promise.reject(new ApiError(message, 0));
  },
);
