import React, { useState } from 'react';
import {
  BrowserRouter,
  Navigate,
  Outlet,
  Route,
  Routes,
  useLocation,
} from 'react-router-dom';
import { AppProvider, useApp } from './context/AppContext';
import { Sidebar } from './components/Sidebar';
import { Topbar } from './components/Topbar';
import { OverviewView } from './components/OverviewView';
import { NewTicketView } from './components/NewTicketView';
import { TicketsListView } from './components/TicketsListView';
import { TicketDetailView } from './components/TicketDetailView';
import { AssistantView } from './components/AssistantView';
import { InsightsView } from './components/InsightsView';
import { NoticesView } from './components/NoticesView';
import { AdminUsersView } from './components/AdminUsersView';
import { StaffAdminPortalView } from './components/StaffAdminPortalView';
import { AuthModal } from './components/AuthModal';
import { LoginPage } from './components/LoginPage';
import { ForgotPasswordPage } from './components/ForgotPasswordPage';
import { ResetPasswordPage } from './components/ResetPasswordPage';
import { VerifyEmailPage } from './components/VerifyEmailPage';
import { CheckCircle2, AlertCircle, X, Loader2, MailWarning, RefreshCw } from 'lucide-react';
import { ApiError } from './api/client';

const getPageTitle = (pathname: string, role?: string): string => {
  if (pathname.startsWith('/tickets/')) return 'Ticket details';
  switch (pathname) {
    case '/overview':
      return 'Overview';
    case '/report':
      return 'Report an issue';
    case '/tickets':
      return 'Ticket queue';
    case '/assistant':
      return 'Campus assistant';
    case '/insights':
      return 'Campus insights';
    case '/notices':
      return 'Campus notices';
    case '/portal':
      return 'Staff & Admin Portal';
    case '/admin':
      return role === 'ADMIN' ? 'Users & access' : 'User directory';
    default:
      return 'CampusPulse AI';
  }
};

const AuthGateLoader: React.FC = () => (
  <div className="min-h-screen bg-[#f5f7fb] text-[#152543] flex flex-col items-center justify-center gap-3">
    <div className="w-12 h-12 rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white font-extrabold flex items-center justify-center text-xl shadow-md shadow-blue-500/20">
      C
    </div>
    <div className="flex items-center gap-2 text-xs font-semibold text-slate-500">
      <Loader2 className="w-4 h-4 animate-spin text-blue-600" />
      <span>Verifying CampusPulse session…</span>
    </div>
  </div>
);

const ProtectedLayout: React.FC = () => {
  const {
    currentUser,
    authChecking,
    flashMessage,
    setFlashMessage,
    showFlash,
    resendVerificationEmail,
    refreshProfile,
  } = useApp();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [authModalOpen, setAuthModalOpen] = useState(false);
  const [resendingVerification, setResendingVerification] = useState(false);
  const [refreshingProfile, setRefreshingProfile] = useState(false);
  const location = useLocation();

  const handleBannerResend = async () => {
    if (!currentUser) return;
    setResendingVerification(true);
    try {
      await resendVerificationEmail(currentUser.email);
    } catch (err) {
      showFlash(
        'error',
        err instanceof ApiError
          ? err.message
          : 'Unable to send verification email right now.'
      );
    } finally {
      setResendingVerification(false);
    }
  };

  const handleBannerRefresh = async () => {
    setRefreshingProfile(true);
    try {
      const updated = await refreshProfile();
      if (updated?.emailVerified) {
        showFlash('success', 'Your email address is now verified!');
      } else {
        showFlash('error', 'Email is still unverified. Click the link in your inbox first.');
      }
    } finally {
      setRefreshingProfile(false);
    }
  };

  if (authChecking) {
    return <AuthGateLoader />;
  }

  if (!currentUser) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  return (
    <div className="min-h-screen bg-[#f5f7fb] text-[#152543] flex">
      {/* Sidebar Navigation */}
      <Sidebar
        mobileOpen={mobileMenuOpen}
        onCloseMobile={() => setMobileMenuOpen(false)}
        onOpenAuth={() => setAuthModalOpen(true)}
      />

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0 lg:pl-72">
        <Topbar
          title={getPageTitle(location.pathname, currentUser.role)}
          onOpenMobile={() => setMobileMenuOpen(true)}
          onOpenAuth={() => setAuthModalOpen(true)}
        />

        {flashMessage && (
          <div className="px-4 sm:px-8 pt-4">
            <div
              className={`p-3.5 rounded-xl border flex items-center justify-between text-xs font-semibold shadow-xs ${
                flashMessage.type === 'success'
                  ? 'bg-emerald-50 text-emerald-800 border-emerald-200'
                  : 'bg-rose-50 text-rose-800 border-rose-200'
              }`}
            >
              <div className="flex items-center gap-2">
                {flashMessage.type === 'success' ? (
                  <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                ) : (
                  <AlertCircle className="w-4 h-4 text-rose-600 shrink-0" />
                )}
                <span>{flashMessage.text}</span>
              </div>
              <button
                onClick={() => setFlashMessage(null)}
                className="p-1 text-slate-400 hover:text-slate-600 cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        )}

        {currentUser.emailVerified === false && (
          <div className="px-4 sm:px-8 pt-4">
            <div className="p-3.5 rounded-xl border border-amber-200 bg-amber-50 text-amber-900 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2.5 text-xs shadow-xs">
              <div className="flex items-start sm:items-center gap-2">
                <MailWarning className="w-4 h-4 text-amber-700 shrink-0 mt-0.5 sm:mt-0" />
                <span>
                  Your email address <strong>{currentUser.email}</strong> is unverified. Verify ownership via the link in your inbox before submitting reports.
                </span>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <button
                  type="button"
                  onClick={handleBannerResend}
                  disabled={resendingVerification}
                  className="px-3 py-1.5 rounded-lg bg-amber-600 hover:bg-amber-700 disabled:opacity-60 text-white font-bold text-[11px] inline-flex items-center gap-1.5 cursor-pointer"
                >
                  {resendingVerification && <Loader2 className="w-3 h-3 animate-spin" />}
                  <span>{resendingVerification ? 'Sending…' : 'Resend Verification Email'}</span>
                </button>
                <button
                  type="button"
                  onClick={handleBannerRefresh}
                  disabled={refreshingProfile}
                  className="px-2.5 py-1.5 rounded-lg border border-amber-300 bg-white hover:bg-amber-100/60 text-amber-900 font-bold text-[11px] inline-flex items-center gap-1 cursor-pointer"
                >
                  <RefreshCw className={`w-3 h-3 ${refreshingProfile ? 'animate-spin' : ''}`} />
                  <span>Check Status</span>
                </button>
              </div>
            </div>
          </div>
        )}

        <main className="flex-1 p-4 sm:p-8 overflow-y-auto">
          <Outlet />
        </main>

        <footer className="px-4 sm:px-8 py-5 border-t border-slate-200/80 bg-white/50 text-center text-xs text-slate-400">
          <p>CampusPulse AI · Smart Campus Issue Reporting & Resolution Platform</p>
        </footer>
      </div>

      <AuthModal isOpen={authModalOpen} onClose={() => setAuthModalOpen(false)} />
    </div>
  );
};

const PublicAuthRoute: React.FC<{ mode: 'login' | 'register' }> = ({ mode }) => {
  const { currentUser, authChecking } = useApp();
  if (authChecking) {
    return <AuthGateLoader />;
  }
  if (currentUser) {
    return <Navigate to="/overview" replace />;
  }
  return <LoginPage initialMode={mode} />;
};

const PublicForgotRoute: React.FC = () => {
  const { currentUser, authChecking } = useApp();
  if (authChecking) {
    return <AuthGateLoader />;
  }
  if (currentUser) {
    return <Navigate to="/overview" replace />;
  }
  return <ForgotPasswordPage />;
};

export default function App() {
  return (
    <BrowserRouter basename={import.meta.env.BASE_URL}>
      <AppProvider>
        <Routes>
          <Route path="/login" element={<PublicAuthRoute mode="login" />} />
          <Route path="/register" element={<PublicAuthRoute mode="register" />} />
          <Route path="/forgot-password" element={<PublicForgotRoute />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/verify-email" element={<VerifyEmailPage />} />

          <Route element={<ProtectedLayout />}>
            <Route path="/overview" element={<OverviewView />} />
            <Route path="/report" element={<NewTicketView />} />
            <Route path="/tickets" element={<TicketsListView />} />
            <Route path="/tickets/:id" element={<TicketDetailView />} />
            <Route path="/assistant" element={<AssistantView />} />
            <Route path="/insights" element={<InsightsView />} />
            <Route path="/notices" element={<NoticesView />} />
            <Route path="/portal" element={<StaffAdminPortalView />} />
            <Route path="/admin" element={<AdminUsersView />} />
          </Route>

          <Route path="*" element={<Navigate to="/overview" replace />} />
        </Routes>
      </AppProvider>
    </BrowserRouter>
  );
}
