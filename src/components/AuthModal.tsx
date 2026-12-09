import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  X,
  Shield,
  Briefcase,
  GraduationCap,
  LogOut,
  Mail,
  Building,
  CheckCircle2,
  AlertCircle,
  Loader2,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { ApiError } from '../api/client';

interface AuthModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const AuthModal: React.FC<AuthModalProps> = ({ isOpen, onClose }) => {
  const { currentUser, logout, resendVerificationEmail } = useApp();
  const navigate = useNavigate();
  const [resending, setResending] = useState(false);
  const [resendFeedback, setResendFeedback] = useState<{
    type: 'success' | 'error';
    text: string;
  } | null>(null);

  if (!isOpen || !currentUser) return null;

  const handleSignOut = async () => {
    await logout();
    onClose();
    navigate('/login', { replace: true });
  };

  const handleResendVerification = async () => {
    setResending(true);
    setResendFeedback(null);
    try {
      const response = await resendVerificationEmail(currentUser.email);
      if (response.emailDelivery && !response.emailDelivery.sent) {
        setResendFeedback({
          type: 'error',
          text: response.emailDelivery.message || response.message,
        });
      } else {
        setResendFeedback({
          type: 'success',
          text: response.message,
        });
      }
    } catch (err) {
      setResendFeedback({
        type: 'error',
        text:
          err instanceof ApiError
            ? err.message
            : 'Unable to send verification email right now.',
      });
    } finally {
      setResending(false);
    }
  };

  const RoleIcon =
    currentUser.role === 'ADMIN'
      ? Shield
      : currentUser.role === 'STAFF'
      ? Briefcase
      : GraduationCap;

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-3xl border border-slate-200 max-w-md w-full p-6 sm:p-7 shadow-2xl relative">
        <button
          onClick={onClose}
          className="absolute right-5 top-5 p-1.5 rounded-full text-slate-400 hover:text-slate-600 hover:bg-slate-100 transition-colors cursor-pointer"
          aria-label="Close"
        >
          <X className="w-4 h-4" />
        </button>

        <div className="text-center mb-6">
          <div className="w-12 h-12 rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white font-extrabold flex items-center justify-center text-xl mx-auto mb-3 shadow-md shadow-blue-500/20">
            {currentUser.fullName.charAt(0).toUpperCase()}
          </div>
          <span className="text-[10px] font-extrabold tracking-widest uppercase text-blue-600">
            Authenticated Session
          </span>
          <h3 className="font-display font-extrabold text-xl sm:text-2xl text-[#152543] mt-1">
            {currentUser.fullName}
          </h3>
          <p className="text-xs text-slate-400 mt-1">
            Signed in with server-verified JWT authorization
          </p>
        </div>

        <div className="space-y-3 mb-6">
          <div className="p-3.5 rounded-2xl bg-slate-50/80 border border-slate-200 space-y-2">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-3 min-w-0">
                <Mail className="w-4 h-4 text-blue-600 shrink-0" />
                <div className="min-w-0">
                  <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                    Email
                  </span>
                  <span className="text-xs font-semibold text-slate-800 truncate block">
                    {currentUser.email}
                  </span>
                </div>
              </div>
              {currentUser.emailVerified ? (
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-emerald-50 text-emerald-700 border border-emerald-200 text-[10px] font-bold shrink-0">
                  <CheckCircle2 className="w-3 h-3" />
                  Verified
                </span>
              ) : (
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-amber-50 text-amber-800 border border-amber-200 text-[10px] font-bold shrink-0">
                  <AlertCircle className="w-3 h-3" />
                  Unverified
                </span>
              )}
            </div>

            {currentUser.emailVerified === false && (
              <div className="pt-2 border-t border-slate-200/80 flex items-center justify-between gap-2">
                <span className="text-[11px] text-slate-500">
                  Verify email ownership to submit reports.
                </span>
                <button
                  type="button"
                  onClick={handleResendVerification}
                  disabled={resending}
                  className="text-[11px] font-bold text-blue-600 hover:text-blue-700 disabled:opacity-60 inline-flex items-center gap-1 cursor-pointer shrink-0"
                >
                  {resending && <Loader2 className="w-3 h-3 animate-spin" />}
                  <span>{resending ? 'Sending…' : 'Resend link'}</span>
                </button>
              </div>
            )}

            {resendFeedback && (
              <p
                className={`text-[11px] font-medium ${
                  resendFeedback.type === 'success' ? 'text-emerald-700' : 'text-rose-600'
                }`}
              >
                {resendFeedback.text}
              </p>
            )}
          </div>

          <div className="p-3.5 rounded-2xl bg-slate-50/80 border border-slate-200 flex items-center gap-3">
            <RoleIcon className="w-4 h-4 text-blue-600 shrink-0" />
            <div>
              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                Role
              </span>
              <span className="text-xs font-semibold text-slate-800 block">
                {currentUser.role}
              </span>
            </div>
          </div>

          {currentUser.departmentName && (
            <div className="p-3.5 rounded-2xl bg-slate-50/80 border border-slate-200 flex items-center gap-3">
              <Building className="w-4 h-4 text-blue-600 shrink-0" />
              <div>
                <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block">
                  Assigned Department
                </span>
                <span className="text-xs font-semibold text-slate-800 block">
                  {currentUser.departmentName}
                </span>
              </div>
            </div>
          )}
        </div>

        <button
          type="button"
          onClick={handleSignOut}
          className="w-full py-2.5 rounded-xl bg-slate-800 hover:bg-slate-900 text-white font-bold text-xs transition-colors cursor-pointer flex items-center justify-center gap-2"
        >
          <LogOut className="w-3.5 h-3.5" />
          <span>Sign Out & Switch Account</span>
        </button>
      </div>
    </div>
  );
};
