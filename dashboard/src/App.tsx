import { Navigate, Route, Routes } from "react-router-dom";
import { AppShell } from "@/components/AppShell";
import { RequireAuth, RequireOperator } from "@/components/RouteGuards";
import LoginPage from "@/pages/Login";
import NotFoundPage from "@/pages/NotFound";
import QueuePage from "@/pages/Queue";
import ReportDetailPage from "@/pages/ReportDetail";

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<RequireAuth />}>
        <Route element={<AppShell />}>
          <Route element={<RequireOperator />}>
            <Route index element={<Navigate to="/queue" replace />} />
            <Route path="/queue" element={<QueuePage />} />
            <Route path="/queue/:id" element={<ReportDetailPage />} />
          </Route>
        </Route>
      </Route>
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
