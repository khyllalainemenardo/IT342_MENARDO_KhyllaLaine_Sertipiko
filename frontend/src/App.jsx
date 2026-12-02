import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import ProtectedRoute, { RoleRedirect } from './auth/ProtectedRoute'
import { ROLES } from './auth/roles'
import AppLayout from './components/AppLayout'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import ForgotPasswordPage from './pages/ForgotPasswordPage'
import ResetPasswordPage from './pages/ResetPasswordPage'
import ProfilePage from './pages/account/ProfilePage'
import ChangePasswordPage from './pages/account/ChangePasswordPage'
import UnauthorizedPage from './pages/UnauthorizedPage'
import NotFoundPage from './pages/NotFoundPage'
import ParticipantDashboard from './pages/participant/ParticipantDashboard'
import MyQrPage from './pages/participant/MyQrPage'
import OrganizerDashboard from './pages/organizer/OrganizerDashboard'
import AdminDashboard from './pages/admin/AdminDashboard'
import UserManagementPage from './pages/admin/UserManagementPage'
import ApprovalsPage from './pages/admin/ApprovalsPage'
import SystemReportsPage from './pages/admin/SystemReportsPage'
import SeminarsPage from './pages/participant/SeminarsPage'
import CertificatesPage from './pages/participant/CertificatesPage'
import OrganizerSeminarsPage from './pages/organizer/SeminarsPage'
import SeminarFormPage from './pages/organizer/SeminarFormPage'
import SeminarDetailPage from './pages/organizer/SeminarDetailPage'
import ScannerPage from './pages/organizer/ScannerPage'
import OrganizerReportsPage from './pages/organizer/ReportsPage'
import VerifyPage from './pages/VerifyPage'

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          {/* Public */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/unauthorized" element={<UnauthorizedPage />} />
          <Route path="/verify" element={<VerifyPage />} />
          <Route path="/verify/:code" element={<VerifyPage />} />

          {/* Any signed-in user → their own dashboard */}
          <Route path="/" element={<RoleRedirect />} />
          <Route path="/dashboard" element={<RoleRedirect />} />

          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route path="/account/profile" element={<ProfilePage />} />
              <Route path="/account/password" element={<ChangePasswordPage />} />
            </Route>
          </Route>

          {/* Participant */}
          <Route element={<ProtectedRoute roles={[ROLES.PARTICIPANT]} />}>
            <Route element={<AppLayout />}>
              <Route path="/participant" element={<ParticipantDashboard />} />
              <Route path="/participant/qr" element={<MyQrPage />} />
              <Route path="/participant/seminars" element={<SeminarsPage />} />
              <Route path="/participant/certificates" element={<CertificatesPage />} />
            </Route>
          </Route>

          {/* Organizer */}
          <Route element={<ProtectedRoute roles={[ROLES.ORGANIZER]} />}>
            <Route element={<AppLayout />}>
              <Route path="/organizer" element={<OrganizerDashboard />} />
              <Route path="/organizer/seminars" element={<OrganizerSeminarsPage />} />
              <Route path="/organizer/seminars/new" element={<SeminarFormPage />} />
              <Route path="/organizer/seminars/:id" element={<SeminarDetailPage />} />
              <Route path="/organizer/seminars/:id/edit" element={<SeminarFormPage />} />
              <Route path="/organizer/scanner" element={<ScannerPage />} />
              <Route path="/organizer/reports" element={<OrganizerReportsPage />} />
            </Route>
          </Route>

          {/* Administrator */}
          <Route element={<ProtectedRoute roles={[ROLES.ADMIN]} />}>
            <Route element={<AppLayout />}>
              <Route path="/admin" element={<AdminDashboard />} />
              <Route path="/admin/users" element={<UserManagementPage />} />
              <Route path="/admin/approvals" element={<ApprovalsPage />} />
              <Route path="/admin/reports" element={<SystemReportsPage />} />
            </Route>
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
