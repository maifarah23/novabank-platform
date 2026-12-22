import { Routes, Route } from "react-router-dom";

import RegistrationPage from "../features/account-opening/pages/RegistrationPage";

import ApplicationStatus from "../features/application-status/pages/ApplicationStatus";

import MainLayout from "./layouts/MainLayout";

function AppRoutes() {
  return (
    <Routes>
      {/* Onboarding pages */}
      <Route path="/" element={<RegistrationPage />} />

      {/* Track an application: public page, no customer navbar */}
      <Route path="/application-status" element={<ApplicationStatus />} />

      {/* Customer Portal pages */}
      <Route element={<MainLayout />}>
        <Route path="/my-card" element={<h1>My Card - Coming Soon</h1>} />
      </Route>

      {/* Not Found */}
      <Route path="*" element={<h1>404 - Page Not Found</h1>} />
    </Routes>
  );
}

export default AppRoutes;
